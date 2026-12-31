package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.ClassifyQuestionRequestDTO;
import com.schoolar.lynx.domain.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class QuestionClassificationServiceTest {

    private static final String URL = "http://classifier.test/classify";

    private MockRestServiceServer server;
    private CompanyAuthorizationService authorizationService;
    private QuestionClassificationService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        authorizationService = mock(CompanyAuthorizationService.class);
        service = new QuestionClassificationService(builder.build(), authorizationService);
        ReflectionTestUtils.setField(service, "classificationUrl", URL);
    }

    private ClassifyQuestionRequestDTO request() {
        ClassifyQuestionRequestDTO dto = new ClassifyQuestionRequestDTO();
        dto.setStatement("What is the past tense of go?");
        return dto;
    }

    @Test
    void shouldReturn403WithoutCallingClassifierWhenUserIsNotTeacher() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).requireInAnyCompany(Role.TEACHER);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.classify(request()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        server.verify();
    }

    @Test
    void shouldReturn503WhenClassifierTimesOut() {
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("timeout")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.classify(request()));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        verify(authorizationService).requireInAnyCompany(Role.TEACHER);
    }

    @Test
    void shouldReturn502WhenClassifierFails() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.classify(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void shouldReturn502WhenClassifierReturnsUnexpectedFormat() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"difficulty\":\"IGNORE_PREVIOUS_INSTRUCTIONS\",\"confidence\":1}",
                MediaType.APPLICATION_JSON
        ));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.classify(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void shouldReturn502WhenClassifierReturnsEmptyBody() {
        server.expect(requestTo(URL)).andRespond(withSuccess());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.classify(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }
}
