package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayCorrectionDetailDTO;
import com.schoolar.lynx.domain.dto.EssayTeacherReviewRequestDTO;
import com.schoolar.lynx.domain.dto.EssayTeacherReviewRequestDTO.CriterionReview;
import com.schoolar.lynx.domain.enums.*;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EssayReviewServiceTest {

    private static final String TEXT = "Je pense que les ecoles doit changer.";
    private static final String[] CODES = {"TASK_COMPLETION", "COHERENCE_COHESION", "SOCIOLINGUISTIC", "LEXICON", "MORPHOSYNTAX"};

    @Mock private EssayCorrectionRepository correctionRepository;
    @Mock private UserCompanyRepository userCompanyRepository;
    @Mock private CourseClassStudentRepository courseClassStudentRepository;
    @Mock private CertificationProfileRegistry profileRegistry;
    @Mock private AuthenticatedUserService authUserService;

    @InjectMocks
    private EssayReviewService service;

    private User student;
    private User teacher;
    private Company company;
    private EssayCorrection correction;

    @BeforeEach
    void setUp() {
        student = User.builder().id(UUID.randomUUID()).name("Aluno").build();
        teacher = User.builder().id(UUID.randomUUID()).name("Professora").build();
        company = Company.builder().id(UUID.randomUUID()).build();
        EssayBaseText baseText = EssayBaseText.builder()
                .id(UUID.randomUUID()).title("Lettre").instructions("Écrivez").minWordCount(250).build();

        correction = EssayCorrection.builder()
                .id(UUID.randomUUID())
                .student(student)
                .baseText(baseText)
                .company(company)
                .attemptNumber(1)
                .profileCode("DELF_B2")
                .profileVersion(1)
                .language(Language.FRENCH)
                .feedbackLanguage(Language.PORTUGUESE)
                .text(TEXT)
                .wordCount(7)
                .aiStatus(EssayAiStatus.COMPLETED)
                .aiScore(new BigDecimal("12.00"))
                .score(new BigDecimal("12.00"))
                .maxScore(new BigDecimal("25.00"))
                .criteria(List.of())
                .errors(List.of())
                .revisionSuggestions(List.of())
                .generalFeedback("")
                .correctedAt(LocalDateTime.now())
                .reviewStatus(EssayReviewStatus.NOT_REQUESTED)
                .build();
    }

    private UserCompany membership(User user, Role role) {
        UserCompany uc = new UserCompany();
        uc.setUser(user);
        uc.setCompany(company);
        uc.setRole(role);
        return uc;
    }

    private void givenStored() {
        when(correctionRepository.findDetailedById(correction.getId())).thenReturn(Optional.of(correction));
    }

    private void givenRole(User user, Role role) {
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(user.getId(), company.getId()))
                .thenReturn(Optional.of(membership(user, role)));
    }

    private void givenTeacherOfStudent(boolean inClass) {
        when(courseClassStudentRepository.existsStudentInActiveClassOfTeacher(
                eq(company.getId()), eq(teacher.getId()), eq(student.getId()), any())).thenReturn(inClass);
    }

    private static EssayTeacherReviewRequestDTO review(List<EssayTeacherComment> comments, double... scores) {
        List<CriterionReview> criteria = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) {
            criteria.add(new CriterionReview(CODES[i], scores[i], " comentário "));
        }
        return new EssayTeacherReviewRequestDTO(criteria, " Bom trabalho ", comments);
    }

    private static EssayTeacherComment mark(String excerpt, int start) {
        return new EssayTeacherComment(excerpt, start, start + excerpt.length(), EssayErrorCategory.AGREEMENT, "doivent", "concordância");
    }

    private void givenReviewerWithAccess() {
        givenStored();
        when(authUserService.get()).thenReturn(teacher);
        givenRole(teacher, Role.TEACHER);
        givenTeacherOfStudent(true);
    }

    private static void assertStatus(HttpStatus expected, Runnable call) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, call::run);
        assertEquals(expected, ex.getStatusCode());
    }

    // ---------- Acesso ----------

    @Test
    void canReview_shouldAllowTeacherOnlyForStudentsOfOwnActiveClasses() {
        givenRole(teacher, Role.TEACHER);
        givenTeacherOfStudent(false);

        assertFalse(service.canReview(correction, teacher.getId()));
    }

    @Test
    void canReview_shouldAllowHeadteacherForAnyStudentOfInstitution() {
        givenRole(teacher, Role.HEADTEACHER);

        assertTrue(service.canReview(correction, teacher.getId()));
        verifyNoInteractions(courseClassStudentRepository);
    }

    @Test
    void canReview_shouldDenyStudentsAndMembersOfOtherInstitutions() {
        User otherStudent = User.builder().id(UUID.randomUUID()).build();
        givenRole(otherStudent, Role.STUDENT);
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(teacher.getId(), company.getId()))
                .thenReturn(Optional.empty());

        assertFalse(service.canReview(correction, otherStudent.getId()));
        assertFalse(service.canReview(correction, teacher.getId()));
    }

    @Test
    void canReview_shouldDenyOwnEssayAndEssayWithoutInstitution() {
        assertFalse(service.canReview(correction, student.getId()));

        correction.setCompany(null);
        assertFalse(service.canReview(correction, teacher.getId()));
    }

    @Test
    void findById_shouldShowCorrectionToItsStudent() {
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());

        assertEquals(correction.getId(), service.findById(correction.getId()).id());
    }

    @Test
    void findById_shouldGiveReviewerTheRubricWhenAiFailed() {
        correction.setAiStatus(EssayAiStatus.FAILED);
        correction.setCriteria(null);
        correction.setReviewStatus(EssayReviewStatus.REQUESTED);
        givenStored();
        when(authUserService.getId()).thenReturn(teacher.getId());
        givenRole(teacher, Role.TEACHER);
        givenTeacherOfStudent(true);
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.of(EssayTestProfiles.delfB2()));

        EssayCorrectionDetailDTO result = service.findById(correction.getId());

        assertNull(result.criteria());
        assertEquals(5, result.rubric().size());
    }

    @Test
    void findById_shouldNotSendRubricToTheStudent() {
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());

        assertTrue(service.findById(correction.getId()).rubric().isEmpty());
        verifyNoInteractions(profileRegistry);
    }

    @Test
    void findById_shouldReturn404ForTeacherOfAnotherClass() {
        givenStored();
        when(authUserService.getId()).thenReturn(teacher.getId());
        givenRole(teacher, Role.TEACHER);
        givenTeacherOfStudent(false);

        assertStatus(HttpStatus.NOT_FOUND, () -> service.findById(correction.getId()));
    }

    @Test
    void findQueue_shouldReturn403ForUserWithoutTeacherRole() {
        when(authUserService.getId()).thenReturn(student.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(student.getId()))
                .thenReturn(List.of(membership(student, Role.STUDENT)));

        assertStatus(HttpStatus.FORBIDDEN, () -> service.findQueue(null, null));
        verifyNoInteractions(correctionRepository);
    }

    // ---------- Pedido de correção ----------

    @Test
    void requestReview_shouldMarkAsRequested() {
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());
        givenRole(student, Role.STUDENT);

        EssayCorrectionDetailDTO result = service.requestReview(correction.getId());

        assertEquals(EssayReviewStatus.REQUESTED, result.reviewStatus());
        assertNotNull(result.reviewRequestedAt());
    }

    @Test
    void requestReview_shouldBeIdempotentWhenAlreadyRequested() {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 20, 10, 0);
        correction.setReviewStatus(EssayReviewStatus.REQUESTED);
        correction.setReviewRequestedAt(requestedAt);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());
        givenRole(student, Role.STUDENT);

        assertEquals(requestedAt, service.requestReview(correction.getId()).reviewRequestedAt());
    }

    @Test
    void requestReview_shouldReturn409WhenAlreadyReviewed() {
        correction.setReviewStatus(EssayReviewStatus.REVIEWED);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());
        givenRole(student, Role.STUDENT);

        assertStatus(HttpStatus.CONFLICT, () -> service.requestReview(correction.getId()));
    }

    @Test
    void requestReview_shouldReturn403ForStudentWithoutInstitution() {
        correction.setCompany(null);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());

        assertStatus(HttpStatus.FORBIDDEN, () -> service.requestReview(correction.getId()));
    }

    @Test
    void requestReview_shouldReturn404ForAnotherStudent() {
        givenStored();
        when(authUserService.getId()).thenReturn(UUID.randomUUID());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.requestReview(correction.getId()));
    }

    // ---------- Revisão ----------

    @Test
    void requestReview_shouldOnlyKeepIntentWhileAiIsRunning() {
        correction.setAiStatus(EssayAiStatus.PENDING);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());
        givenRole(student, Role.STUDENT);

        EssayCorrectionDetailDTO result = service.requestReview(correction.getId());

        assertTrue(result.requestTeacherReview());
        assertEquals(EssayReviewStatus.NOT_REQUESTED, result.reviewStatus());
    }

    @Test
    void requestReview_shouldSendFailedAttemptToTeacher() {
        correction.setAiStatus(EssayAiStatus.FAILED);
        correction.setAiScore(null);
        correction.setRequestTeacherReview(true);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());
        givenRole(student, Role.STUDENT);

        EssayCorrectionDetailDTO result = service.requestReview(correction.getId());

        assertEquals(EssayReviewStatus.REQUESTED, result.reviewStatus());
        assertNull(result.aiScore());
    }

    @Test
    void declineReview_shouldDropTeacherReviewIntent() {
        correction.setAiStatus(EssayAiStatus.FAILED);
        correction.setRequestTeacherReview(true);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());

        EssayCorrectionDetailDTO result = service.declineReview(correction.getId());

        assertFalse(result.requestTeacherReview());
        assertEquals(EssayReviewStatus.NOT_REQUESTED, result.reviewStatus());
    }

    @Test
    void declineReview_shouldReturn409WhenAlreadyRequested() {
        correction.setReviewStatus(EssayReviewStatus.REQUESTED);
        givenStored();
        when(authUserService.getId()).thenReturn(student.getId());

        assertStatus(HttpStatus.CONFLICT, () -> service.declineReview(correction.getId()));
    }

    @Test
    void declineReview_shouldReturn404ForAnotherStudent() {
        givenStored();
        when(authUserService.getId()).thenReturn(UUID.randomUUID());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.declineReview(correction.getId()));
    }

    @Test
    void review_shouldSaveReviewWithScoreAsSumOfCriteriaAndKeepAiScore() {
        givenReviewerWithAccess();
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.of(EssayTestProfiles.delfB2()));

        EssayCorrectionDetailDTO result = service.review(correction.getId(),
                review(List.of(mark("ecoles doit", TEXT.indexOf("ecoles doit"))), 4, 3.5, 4, 3, 2.5));

        assertEquals(17, result.score());
        assertEquals(12, result.aiScore());
        assertEquals(EssayReviewStatus.REVIEWED, result.reviewStatus());
        assertEquals("Professora", result.teacherReview().reviewerName());
        assertEquals("Bom trabalho", result.teacherReview().generalComment());
        assertEquals("comentário", result.teacherReview().criteria().getFirst().comment());
        assertEquals(1, result.teacherReview().comments().size());
        assertEquals(teacher, correction.getReviewer());
    }

    @Test
    void review_shouldReturn404ForTeacherOfAnotherClass() {
        givenStored();
        when(authUserService.get()).thenReturn(teacher);
        givenRole(teacher, Role.TEACHER);
        givenTeacherOfStudent(false);

        assertStatus(HttpStatus.NOT_FOUND, () -> service.review(correction.getId(), review(List.of(), 4, 4, 4, 4, 4)));
        assertNull(correction.getTeacherReview());
    }

    @Test
    void review_shouldRejectMissingOrInvalidCriterionScore() {
        givenReviewerWithAccess();
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.of(EssayTestProfiles.delfB2()));

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(), review(List.of(), 4, 4, 4, 4)));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(), review(List.of(), 6, 4, 4, 4, 4)));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(), review(List.of(), 4.3, 4, 4, 4, 4)));
        assertNull(correction.getTeacherReview());
    }

    @Test
    void review_shouldRejectMarksThatDoNotMatchTheText() {
        givenReviewerWithAccess();
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.of(EssayTestProfiles.delfB2()));
        int start = TEXT.indexOf("doit");

        // Trecho diferente do texto nas mesmas posições
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(),
                review(List.of(new EssayTeacherComment("dois", start, start + 4, null, "", "")), 4, 4, 4, 4, 4)));
        // Fora do texto
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(),
                review(List.of(new EssayTeacherComment("x", TEXT.length(), TEXT.length() + 1, null, "", "")), 4, 4, 4, 4, 4)));
    }

    @Test
    void review_shouldRejectOverlappingMarks() {
        givenReviewerWithAccess();
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.of(EssayTestProfiles.delfB2()));
        int start = TEXT.indexOf("ecoles doit");

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.review(correction.getId(), review(List.of(
                mark("ecoles doit", start),
                mark("doit", TEXT.indexOf("doit"))
        ), 4, 4, 4, 4, 4)));
    }

    @Test
    void review_shouldReturn409WhenProfileVersionIsUnavailable() {
        givenReviewerWithAccess();
        when(profileRegistry.find("DELF_B2", 1)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.CONFLICT, () -> service.review(correction.getId(), review(List.of(), 4, 4, 4, 4, 4)));
    }
}
