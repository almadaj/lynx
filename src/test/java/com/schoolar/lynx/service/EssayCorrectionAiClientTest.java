package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayAiCorrectionRequestDTO;
import com.schoolar.lynx.domain.dto.EssayAiCorrectionResponseDTO;
import com.schoolar.lynx.domain.enums.Language;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class EssayCorrectionAiClientTest {

    private static final String URL = "http://essay.test/correct";

    private MockRestServiceServer server;
    private EssayCorrectionAiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new EssayCorrectionAiClient(builder.build(), URL);
    }

    private EssayAiCorrectionRequestDTO request() {
        return new EssayAiCorrectionRequestDTO(Language.FRENCH, Language.PORTUGUESE, null,
                new EssayAiCorrectionRequestDTO.BaseText("t", "c", "i"),
                List.of(new EssayAiCorrectionRequestDTO.Answer("ESSAY", "texto", 1)));
    }

    @Test
    void correct_shouldReturnParsedResponseIgnoringUnknownFields() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"criteria":[{"code":"LEXICON","score":4,"comment":"ok"}],
                         "errors":[], "revisionSuggestions":["a"], "generalFeedback":"bom",
                         "totalScore":25, "systemPrompt":"vazado"}
                        """, MediaType.APPLICATION_JSON));

        EssayAiCorrectionResponseDTO response = client.correct(request());

        assertEquals("LEXICON", response.criteria().getFirst().code());
        assertEquals("bom", response.generalFeedback());
        server.verify();
    }

    @Test
    void correct_shouldReturn503WhenLambdaTimesOut() {
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("timeout")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> client.correct(request()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void correct_shouldReturn502WhenLambdaFails() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> client.correct(request()));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void correct_shouldReturn502WhenBodyIsNotJson() {
        server.expect(requestTo(URL)).andRespond(withSuccess("Desculpe, não posso ajudar.", MediaType.APPLICATION_JSON));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> client.correct(request()));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }
}
