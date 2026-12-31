package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.RegisterAlternativeDTO;
import com.schoolar.lynx.domain.enums.Difficulty;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.QuestionType;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.Question;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.QuestionAlternativesRepository;
import com.schoolar.lynx.repository.QuestionRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Testes unitários do QuestionService.
 *
 * Padrão usado (Arrange / Act / Assert):
 *  - Arrange: monta os dados e configura os mocks (when(...).thenReturn(...))
 *  - Act:     chama o método do service
 *  - Assert:  verifica o resultado (assertEquals...) ou as interações (verify...)
 *
 * Os repositórios e serviços são @Mock: não acessam banco, só retornam o que mandarmos.
 * O @InjectMocks cria o QuestionService real injetando esses mocks no construtor.
 */
@ExtendWith(MockitoExtension.class)
class QuestionServiceTest {

    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionAlternativesRepository alternativesRepository;
    @Mock private AuthenticatedUserService authUserService;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyAuthorizationService authorizationService;
    @Mock private UserCompanyRepository userCompanyRepository;

    @InjectMocks
    private QuestionService service;

    private User author;
    private Company company;
    private Question question;

    @BeforeEach
    void setup() {
        author = new User();
        author.setId(UUID.randomUUID());

        company = new Company();
        company.setId(UUID.randomUUID());

        question = Question.builder()
                .id(UUID.randomUUID())
                .author(author)
                .company(company)
                .privacy(0) // pública
                .difficulty(Difficulty.EASY)
                .questionType(QuestionType.MULTIPLE_CHOICE)
                .body("Quanto é 2 + 2?")
                .language(Language.values()[0])
                .build();
    }

    // ---------- delete ----------

    @Test
    void delete_shouldSoftDelete_whenUserIsAuthor() {
        when(authUserService.get()).thenReturn(author);
        when(questionRepository.findById(question.getId())).thenReturn(Optional.of(question));

        String result = service.delete(question.getId());

        assertEquals("Questão deletada com sucesso", result);
        assertNotNull(question.getDeletedAt(), "deletedAt deveria ter sido preenchido");
        verify(authorizationService).require(Role.TEACHER, company.getId());
    }

    @Test
    void delete_shouldThrowForbidden_whenUserIsNotAuthor() {
        User otherUser = new User();
        otherUser.setId(UUID.randomUUID());

        when(authUserService.get()).thenReturn(otherUser);
        when(questionRepository.findById(question.getId())).thenReturn(Optional.of(question));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.delete(question.getId())
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertNull(question.getDeletedAt(), "a questão não deveria ter sido deletada");
    }

    // ---------- findById ----------

    @Test
    void findById_shouldThrowNotFound_whenQuestionDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(questionRepository.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.findById(id)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---------- leitura do banco por aluno ----------

    @Test
    void findById_shouldThrowForbidden_whenUserIsNotTeacherInAnyCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).requireInAnyCompany(Role.TEACHER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.findById(question.getId())
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(questionRepository, alternativesRepository);
    }

    @Test
    void findAlternatives_shouldThrowForbidden_whenUserIsNotTeacherInAnyCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).requireInAnyCompany(Role.TEACHER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.findAlternatives(question.getId())
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(questionRepository, alternativesRepository);
    }

    @Test
    void findAll_shouldThrowForbidden_whenUserIsNotTeacherInAnyCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).requireInAnyCompany(Role.TEACHER);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.findAll(null, null, null, null, null, null, Pageable.unpaged())
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(questionRepository);
    }

    // ---------- addAlternativesToQuestion ----------

    @Test
    void addAlternatives_shouldSave_whenAlternativesAreValid() {
        when(questionRepository.findById(question.getId())).thenReturn(Optional.of(question));
        when(authUserService.get()).thenReturn(author);

        List<RegisterAlternativeDTO> alternatives = List.of(
                alternative(1, "3", false),
                alternative(2, "4", true)
        );

        service.addAlternativesToQuestion(question.getId(), alternatives);

        verify(alternativesRepository).saveAll(anyList());
    }

    @Test
    void addAlternatives_shouldThrowBadRequest_whenNoAlternativeIsCorrect() {
        when(questionRepository.findById(question.getId())).thenReturn(Optional.of(question));
        when(authUserService.get()).thenReturn(author);

        List<RegisterAlternativeDTO> alternatives = List.of(
                alternative(1, "3", false),
                alternative(2, "5", false)
        );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.addAlternativesToQuestion(question.getId(), alternatives)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(alternativesRepository, never()).saveAll(any());
    }

    // helper para deixar os testes mais legíveis
    private RegisterAlternativeDTO alternative(int order, String text, boolean correct) {
        RegisterAlternativeDTO dto = new RegisterAlternativeDTO();
        dto.setAltOrder(order);
        dto.setAlternativeText(text);
        dto.setCorrect(correct);
        return dto;
    }
}
