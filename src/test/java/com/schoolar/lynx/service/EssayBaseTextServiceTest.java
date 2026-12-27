package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayBaseTextRequestDTO;
import com.schoolar.lynx.domain.dto.EssayBaseTextResponseDTO;
import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.EssayBaseText;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.EssayBaseTextRepository;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EssayBaseTextServiceTest {

    @Mock private EssayBaseTextRepository baseTextRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private UserCompanyRepository userCompanyRepository;
    @Mock private AuthenticatedUserService authUserService;
    @Mock private CompanyAuthorizationService authorizationService;

    @InjectMocks
    private EssayBaseTextService service;

    private User author;
    private User otherUser;
    private Company company;
    private EssayBaseText baseText;

    @BeforeEach
    void setUp() {
        author = User.builder().id(UUID.randomUUID()).name("Professor").build();
        otherUser = User.builder().id(UUID.randomUUID()).name("Outro").build();
        company = Company.builder().id(UUID.randomUUID()).build();
        baseText = EssayBaseText.builder()
                .id(UUID.randomUUID())
                .author(author)
                .company(company)
                .title("Título")
                .content("Texto")
                .instructions("Enunciado")
                .category(EssayCategory.EDUCATION)
                .language(Language.FRENCH)
                .recommendedLevel(EssayRecommendedLevel.B1_B2)
                .minWordCount(160)
                .privacy(1)
                .build();
    }

    private EssayBaseTextRequestDTO request(UUID companyId) {
        return new EssayBaseTextRequestDTO(companyId, "  L'école  ", "Contenu​", "Consigne",
                EssayCategory.EDUCATION, Language.FRENCH, EssayRecommendedLevel.B1_B2, 250, 0);
    }

    private UserCompany membership(Company membershipCompany, Role role) {
        UserCompany uc = new UserCompany();
        uc.setCompany(membershipCompany);
        uc.setRole(role);
        return uc;
    }

    private void givenStored() {
        when(baseTextRepository.findWithAuthorByIdAndDeletedAtIsNull(baseText.getId())).thenReturn(Optional.of(baseText));
    }

    @Test
    void findById_shouldShowInstitutionalTextToStudentOfTheInstitution() {
        givenStored();
        when(authUserService.getId()).thenReturn(otherUser.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(otherUser.getId()))
                .thenReturn(List.of(membership(company, Role.STUDENT)));

        EssayBaseTextResponseDTO result = service.findById(baseText.getId());

        assertEquals("Texto", result.content());
        assertEquals("Professor", result.authorName());
    }

    @Test
    void findById_shouldReturn404ForInstitutionalTextOfAnotherInstitution() {
        givenStored();
        when(authUserService.getId()).thenReturn(otherUser.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(otherUser.getId()))
                .thenReturn(List.of(membership(Company.builder().id(UUID.randomUUID()).build(), Role.PRINCIPAL)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findById(baseText.getId()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void findById_shouldReturn404ForPrivateTextOfAnotherAuthor() {
        baseText.setPrivacy(2);
        givenStored();
        when(authUserService.getId()).thenReturn(otherUser.getId());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findById(baseText.getId()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void create_shouldUseLoggedUserAsAuthorAndSanitizeTexts() {
        when(authUserService.get()).thenReturn(author);
        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(baseTextRepository.save(any(EssayBaseText.class))).thenAnswer(inv -> inv.getArgument(0));

        EssayBaseTextResponseDTO result = service.create(request(company.getId()));

        verify(authorizationService).require(Role.TEACHER, company.getId());
        assertEquals(author.getId(), result.authorId());
        assertEquals("L'école", result.title());
        assertEquals("Contenu", result.content());
    }

    @Test
    void create_shouldReturn403WhenUserIsNotTeacher() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.TEACHER, company.getId());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request(company.getId())));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(baseTextRepository, never()).save(any());
    }

    @Test
    void create_shouldRequireCompany() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request(null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void update_shouldReturn403ForUserThatIsNotTheAuthor() {
        givenStored();
        when(authUserService.getId()).thenReturn(otherUser.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(otherUser.getId()))
                .thenReturn(List.of(membership(company, Role.PRINCIPAL)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(baseText.getId(), request(null)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("Título", baseText.getTitle());
    }

    @Test
    void update_shouldKeepCompanyWhenAuthorEdits() {
        givenStored();
        when(authUserService.getId()).thenReturn(author.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(author.getId()))
                .thenReturn(List.of(membership(company, Role.TEACHER)));

        EssayBaseTextResponseDTO result = service.update(baseText.getId(), request(UUID.randomUUID()));

        assertEquals(company.getId(), result.companyId());
        assertEquals(0, result.privacy());
        verify(authorizationService).require(Role.TEACHER, company.getId());
    }

    @Test
    void delete_shouldSoftDeleteWhenAuthor() {
        givenStored();
        when(authUserService.getId()).thenReturn(author.getId());
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(author.getId()))
                .thenReturn(List.of(membership(company, Role.TEACHER)));

        service.delete(baseText.getId());

        assertNotNull(baseText.getDeletedAt());
        verify(baseTextRepository, never()).delete(any(EssayBaseText.class));
    }
}
