package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayCorrectionDetailDTO;
import com.schoolar.lynx.domain.dto.EssayCorrectionSummaryDTO;
import com.schoolar.lynx.domain.dto.EssayRubricCriterionDTO;
import com.schoolar.lynx.domain.dto.EssayTeacherReviewRequestDTO;
import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.EssayMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.specification.EssayCorrectionSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Predicate;

/**
 * Correção pelo professor: pedido do aluno, fila por papel e revisão.
 * Professor revisa alunos das próprias turmas ativas; HEADTEACHER+ revisa a instituição inteira.
 */
@Service
@RequiredArgsConstructor
public class EssayReviewService {

    static final int QUEUE_LIMIT = 200;
    private static final String NOT_FOUND = "Correção não encontrada";

    private final EssayCorrectionRepository correctionRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final CourseClassStudentRepository courseClassStudentRepository;
    private final CertificationProfileRegistry profileRegistry;
    private final AuthenticatedUserService authUserService;

    @Transactional(readOnly = true)
    public List<EssayCorrectionSummaryDTO> findQueue(EssayReviewStatus reviewStatus, String search) {
        UUID reviewerId = authUserService.getId();
        List<UserCompany> memberships = userCompanyRepository.findAllByUserIdAndActiveTrue(reviewerId);

        List<UUID> wholeCompanyIds = companyIds(memberships, role -> role.hasPermission(Role.HEADTEACHER));
        List<UUID> teacherCompanyIds = companyIds(memberships, role -> role == Role.TEACHER);

        if (wholeCompanyIds.isEmpty() && teacherCompanyIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente");
        }

        LocalDateTime now = LocalDateTime.now();
        List<EssayCorrection> corrections = correctionRepository.findAll(
                EssayCorrectionSpecification.reviewableBy(reviewerId, wholeCompanyIds, teacherCompanyIds, now)
                        .and(EssayCorrectionSpecification.visibleInQueue())
                        .and(EssayCorrectionSpecification.filter(reviewStatus, search))
                        .and(EssayCorrectionSpecification.queueOrder()),
                PageRequest.of(0, QUEUE_LIMIT)
        ).getContent();

        Map<String, String> classNames = classNames(corrections, now);

        return corrections.stream()
                .map(correction -> EssayMapper.toSummaryDTO(correction, classNames.get(classKey(correction))))
                .toList();
    }

    /**
     * O aluno vê a própria correção; quem pode revisá-la também. Os demais recebem 404.
     */
    @Transactional(readOnly = true)
    public EssayCorrectionDetailDTO findById(UUID id) {
        UUID userId = authUserService.getId();
        EssayCorrection correction = getCorrection(id);

        if (correction.getStudent().getId().equals(userId)) {
            return EssayMapper.toDetailDTO(correction, className(correction));
        }

        if (!canReview(correction, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }

        return toReviewerDetailDTO(correction);
    }

    @Transactional
    public EssayCorrectionDetailDTO requestReview(UUID id) {
        UUID studentId = authUserService.getId();
        EssayCorrection correction = getCorrection(id);

        if (!correction.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }

        // Sem instituição não há professor para corrigir (ex.: aluno independente).
        boolean member = correction.getCompany() != null && userCompanyRepository
                .findByUserIdAndCompanyIdAndActiveTrue(studentId, correction.getCompany().getId())
                .isPresent();
        if (!member) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "A correção por professor exige vínculo com uma instituição"
            );
        }

        // Com a IA em andamento, o pedido vira REQUESTED quando ela terminar
        if (correction.getAiStatus() == EssayAiStatus.PENDING
                && correction.getReviewStatus() == EssayReviewStatus.NOT_REQUESTED) {
            correction.setRequestTeacherReview(true);
            return EssayMapper.toDetailDTO(correction, className(correction));
        }

        switch (correction.getReviewStatus()) {
            case NOT_REQUESTED -> {
                correction.setRequestTeacherReview(true);
                correction.setReviewStatus(EssayReviewStatus.REQUESTED);
                correction.setReviewRequestedAt(LocalDateTime.now());
            }
            case REQUESTED -> {
                // Pedido repetido: nada muda
            }
            case REVIEWED -> throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Esta redação já foi corrigida por um professor"
            );
        }

        return EssayMapper.toDetailDTO(correction, className(correction));
    }

    /**
     * O aluno marcou a correção do professor no envio, mas a IA falhou e ele respondeu que não
     * quer mais enviar. Só desfaz a intenção: um pedido já feito (REQUESTED) não é cancelado aqui.
     */
    @Transactional
    public EssayCorrectionDetailDTO declineReview(UUID id) {
        UUID studentId = authUserService.getId();
        EssayCorrection correction = getCorrection(id);

        if (!correction.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }

        if (correction.getReviewStatus() != EssayReviewStatus.NOT_REQUESTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O pedido ao professor já foi enviado"
            );
        }

        correction.setRequestTeacherReview(false);
        return EssayMapper.toDetailDTO(correction, className(correction));
    }

    /**
     * Grava ou sobrescreve a revisão. A nota da IA continua guardada em aiScore.
     */
    @Transactional
    public EssayCorrectionDetailDTO review(UUID id, EssayTeacherReviewRequestDTO dto) {
        User reviewer = authUserService.get();
        EssayCorrection correction = getCorrection(id);

        if (!canReview(correction, reviewer.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }

        CertificationProfile profile = profileRegistry
                .find(correction.getProfileCode(), correction.getProfileVersion())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "O perfil de certificação desta correção não está mais disponível"
                ));

        List<EssayCriterionResult> criteria = validateCriteria(dto.criteria(), profile);
        List<EssayTeacherComment> comments = validateComments(dto.comments(), correction.getText());
        double score = criteria.stream().mapToDouble(EssayCriterionResult::score).sum();

        correction.setTeacherReview(new EssayTeacherReview(
                criteria,
                comments,
                dto.generalComment() == null ? "" : dto.generalComment().strip()
        ));
        correction.setScore(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP));
        correction.setReviewer(reviewer);
        correction.setReviewedAt(LocalDateTime.now());
        correction.setReviewStatus(EssayReviewStatus.REVIEWED);

        return EssayMapper.toDetailDTO(correction, className(correction), EssayMapper.toRubricDTO(profile));
    }

    boolean canReview(EssayCorrection correction, UUID userId) {
        if (correction.getCompany() == null || correction.getStudent().getId().equals(userId)) {
            return false;
        }

        UUID companyId = correction.getCompany().getId();
        Optional<Role> role = userCompanyRepository
                .findByUserIdAndCompanyIdAndActiveTrue(userId, companyId)
                .map(UserCompany::getRole);

        if (role.isEmpty() || !role.get().hasPermission(Role.TEACHER)) {
            return false;
        }

        return role.get().hasPermission(Role.HEADTEACHER)
                || courseClassStudentRepository.existsStudentInActiveClassOfTeacher(
                companyId, userId, correction.getStudent().getId(), LocalDateTime.now());
    }

    // O revisor recebe a grade do perfil, necessária quando a IA não deu os critérios
    private EssayCorrectionDetailDTO toReviewerDetailDTO(EssayCorrection correction) {
        List<EssayRubricCriterionDTO> rubric = profileRegistry
                .find(correction.getProfileCode(), correction.getProfileVersion())
                .map(EssayMapper::toRubricDTO)
                .orElse(List.of());

        return EssayMapper.toDetailDTO(correction, className(correction), rubric);
    }

    private EssayCorrection getCorrection(UUID id) {
        return correctionRepository.findDetailedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND));
    }

    private static List<EssayCriterionResult> validateCriteria(
            List<EssayTeacherReviewRequestDTO.CriterionReview> received,
            CertificationProfile profile
    ) {
        Map<String, EssayTeacherReviewRequestDTO.CriterionReview> byCode = new HashMap<>();
        for (EssayTeacherReviewRequestDTO.CriterionReview item : received) {
            if (byCode.putIfAbsent(item.code(), item) != null) {
                throw badRequest("Critério repetido: " + item.code());
            }
        }

        if (byCode.size() != profile.criteria().size()
                || !profile.criteria().stream().allMatch(c -> byCode.containsKey(c.code()))) {
            throw badRequest("Informe a nota de todos os critérios do perfil, e só deles");
        }

        List<EssayCriterionResult> criteria = new ArrayList<>();
        for (CertificationProfile.Criterion definition : profile.criteria()) {
            EssayTeacherReviewRequestDTO.CriterionReview item = byCode.get(definition.code());
            double score = item.score();

            if (score < 0 || score > definition.maxScore() || !isMultipleOf(score, profile.scoreStep())) {
                throw badRequest("Nota inválida para " + definition.label() + ": use de 0 a "
                        + definition.maxScore() + " em passos de " + profile.scoreStep());
            }

            criteria.add(new EssayCriterionResult(
                    definition.code(),
                    definition.taskCode(),
                    definition.label(),
                    score,
                    definition.maxScore(),
                    item.comment() == null ? "" : item.comment().strip()
            ));
        }
        return criteria;
    }

    /**
     * As posições vêm da seleção no front e precisam bater exatamente com o texto gravado,
     * sem sobreposição entre marcações.
     */
    private static List<EssayTeacherComment> validateComments(List<EssayTeacherComment> received, String text) {
        if (received == null || received.isEmpty()) {
            return List.of();
        }

        List<EssayTeacherComment> sorted = received.stream()
                .sorted(Comparator.comparingInt(EssayTeacherComment::startIndex))
                .toList();

        int previousEnd = 0;
        for (EssayTeacherComment comment : sorted) {
            int start = comment.startIndex();
            int end = comment.endIndex();

            if (start < 0 || end <= start || end > text.length()
                    || !text.substring(start, end).equals(comment.excerpt())) {
                throw badRequest("Marcação fora do texto da redação");
            }
            if (start < previousEnd) {
                throw badRequest("Marcações não podem se sobrepor");
            }
            if (length(comment.comment()) > 1000 || length(comment.suggestion()) > 1000) {
                throw badRequest("Comentário da marcação muito longo");
            }
            previousEnd = end;
        }

        return sorted.stream()
                .map(comment -> new EssayTeacherComment(
                        comment.excerpt(),
                        comment.startIndex(),
                        comment.endIndex(),
                        comment.category(),
                        comment.suggestion() == null ? "" : comment.suggestion().strip(),
                        comment.comment() == null ? "" : comment.comment().strip()
                ))
                .toList();
    }

    private String className(EssayCorrection correction) {
        return classNames(List.of(correction), LocalDateTime.now()).get(classKey(correction));
    }

    private Map<String, String> classNames(List<EssayCorrection> corrections, LocalDateTime now) {
        Set<UUID> studentIds = new HashSet<>();
        Set<UUID> companyIds = new HashSet<>();
        for (EssayCorrection correction : corrections) {
            if (correction.getCompany() != null) {
                studentIds.add(correction.getStudent().getId());
                companyIds.add(correction.getCompany().getId());
            }
        }
        // HashMap aceita get(null), usado para correções sem instituição.
        Map<String, String> names = new HashMap<>();
        if (studentIds.isEmpty()) {
            return names;
        }

        // A consulta vem ordenada pela turma mais recente: fica a primeira de cada aluno.
        courseClassStudentRepository.findActiveClassNames(studentIds, companyIds, now)
                .forEach(row -> names.putIfAbsent(row.getStudentId() + ":" + row.getCompanyId(), row.getClassName()));
        return names;
    }

    private static String classKey(EssayCorrection correction) {
        return correction.getCompany() == null
                ? null
                : correction.getStudent().getId() + ":" + correction.getCompany().getId();
    }

    private static List<UUID> companyIds(List<UserCompany> memberships, Predicate<Role> filter) {
        return memberships.stream()
                .filter(uc -> filter.test(uc.getRole()))
                .map(uc -> uc.getCompany().getId())
                .toList();
    }

    private static boolean isMultipleOf(double value, double step) {
        double ratio = value / step;
        return Math.abs(ratio - Math.rint(ratio)) < 1e-9;
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
