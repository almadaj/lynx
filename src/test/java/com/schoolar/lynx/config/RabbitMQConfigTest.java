package com.schoolar.lynx.config;

import com.schoolar.lynx.exception.NonRetryableMessageException;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.support.ListenerExecutionFailedException;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RabbitMQConfigTest {

    @Test
    void shouldNotRetryNonRetryableMessageEvenWhenWrappedByListener() {
        Throwable error = new ListenerExecutionFailedException(
                "falha no listener",
                new NonRetryableMessageException("Tipo de evento desconhecido: X")
        );

        assertFalse(RabbitMQConfig.isRetryable(error));
    }

    @Test
    void shouldRetryTransientFailures() {
        Throwable error = new ListenerExecutionFailedException(
                "falha no listener",
                new DataAccessResourceFailureException("conexão recusada")
        );

        assertTrue(RabbitMQConfig.isRetryable(error));
    }

    @Test
    void shouldRetryBusinessFailuresFromHandlers() {
        assertTrue(RabbitMQConfig.isRetryable(new IllegalArgumentException("Instituição não encontrada")));
    }
}
