package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayBaseTextRequestDTO;
import com.schoolar.lynx.domain.dto.EssayBaseTextResponseDTO;
import com.schoolar.lynx.domain.dto.EssayBaseTextSummaryDTO;
import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.QuestionAuthorFilter;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.EssayMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.EssayBaseText;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.EssayBaseTextRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.specification.EssayBaseTextSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EssayBaseTextService {

    private static final String NOT_FOUND = "Texto de base não encontrado";

    private final EssayBaseTextRepository baseTextRepository;
    private final CompanyRepository companyRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final AuthenticatedUserService authUserService;
    private final CompanyAuthorizationService authorizationService;

    @Transactional(readOnly = true)
    public List<EssayBaseTextSummaryDTO> findAll(
            String search,
            Integer privacy,
            EssayCategory category,
            Language language,
            EssayRecommendedLevel recommendedLevel,
            QuestionAuthorFilter author
    ) {
        UUID userId = authUserService.getId();

        return baseTextRepository.findAll(
                        EssayBaseTextSpecification.visibleTo(userId, activeCompanyIds(userId))
                                .and(EssayBaseTextSpecification.filter(search, privacy, category, language, recommendedLevel))
                                .and(EssayBaseTextSpecification.byAuthor(author, userId)),
                        Sort.by(Sort.Direction.DESC, "createdAt")
                )
                .stream()
                .map(EssayMapper::toSummaryDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public EssayBaseTextResponseDTO findById(UUID id) {
        return EssayMapper.toResponseDTO(getVisible(id, authUserService.getId()));
    }

    /**
     * Texto de base que o usuário pode ver. Invisível ou excluído responde 404,
     * para não revelar que o id existe.
     */
    @Transactional(readOnly = true)
    public EssayBaseText getVisible(UUID id, UUID userId) {
        EssayBaseText baseText = baseTextRepository.findWithAuthorByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND));

        if (!canView(baseText, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }

        return baseText;
    }

    @Transactional
    public EssayBaseTextResponseDTO create(EssayBaseTextRequestDTO dto) {
        if (dto.companyId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a instituição do texto de base");
        }

        authorizationService.require(Role.TEACHER, dto.companyId());
        User author = authUserService.get();
        Company company = companyRepository.findById(dto.companyId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada"));

        EssayBaseText saved = baseTextRepository.save(EssayMapper.toEntity(dto, author, company));
        return EssayMapper.toResponseDTO(saved);
    }

    @Transactional
    public EssayBaseTextResponseDTO update(UUID id, EssayBaseTextRequestDTO dto) {
        EssayBaseText baseText = getOwned(id, "Somente o autor pode alterar");

        EssayMapper.updateEntity(baseText, dto);
        return EssayMapper.toResponseDTO(baseText);
    }

    /**
     * Exclusão lógica: as correções já feitas continuam ligadas ao texto.
     */
    @Transactional
    public void delete(UUID id) {
        EssayBaseText baseText = getOwned(id, "Somente o autor pode excluir");

        baseText.setDeletedAt(LocalDateTime.now());
    }

    private EssayBaseText getOwned(UUID id, String forbiddenMessage) {
        UUID userId = authUserService.getId();
        EssayBaseText baseText = getVisible(id, userId);

        if (!baseText.getAuthor().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, forbiddenMessage);
        }

        authorizationService.require(Role.TEACHER, baseText.getCompany().getId());
        return baseText;
    }

    private boolean canView(EssayBaseText baseText, UUID userId) {
        return switch (baseText.getPrivacy()) {
            case 0 -> true;
            case 1 -> activeCompanyIds(userId).contains(baseText.getCompany().getId());
            case 2 -> baseText.getAuthor().getId().equals(userId);
            default -> false;
        };
    }

    private List<UUID> activeCompanyIds(UUID userId) {
        return userCompanyRepository.findAllByUserIdAndActiveTrue(userId)
                .stream()
                .map(uc -> uc.getCompany().getId())
                .toList();
    }
}
