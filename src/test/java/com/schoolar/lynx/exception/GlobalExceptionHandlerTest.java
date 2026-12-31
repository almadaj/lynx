package com.schoolar.lynx.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void invalidInputShouldReturn400WithUserMessage() {
        ResponseEntity<Map<String, String>> response =
                handler.handleInvalidInput(new InvalidInputException("O arquivo está vazio."));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("O arquivo está vazio.", response.getBody().get("error"));
    }

    @Test
    void unexpectedExceptionShouldNotExposeItsMessage() {
        ResponseEntity<Map<String, String>> response =
                handler.handleGeneric(new IllegalArgumentException("Invalid UUID string: abc"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Erro interno do servidor", response.getBody().get("error"));
    }

    @Test
    void uploadTooLargeShouldReturn413() {
        ResponseEntity<Map<String, String>> response =
                handler.handleMaxUploadSizeExceeded(new MaxUploadSizeExceededException(1L));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, response.getStatusCode());
    }

    @Test
    void emailAlreadyRegisteredShouldUseErrorKey() {
        ResponseEntity<Map<String, String>> response =
                handler.handleEmailAlreadyRegistered(new EmailAlreadyRegisteredException());

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Este e-mail já está cadastrado.", response.getBody().get("error"));
    }
}
