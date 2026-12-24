package com.schoolar.lynx.notification.messaging.consumer;

import com.schoolar.lynx.domain.event.EventWrapper;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.exception.NonRetryableMessageException;
import com.schoolar.lynx.notification.application.handler.ClassCreatedHandler;
import com.schoolar.lynx.notification.application.handler.UserJoinedCompanyHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassCreatedConsumerTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Mock
    private ClassCreatedHandler classCreatedHandler;
    @Mock
    private UserJoinedCompanyHandler userJoinedCompanyHandler;

    private ClassCreatedConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ClassCreatedConsumer(objectMapper, classCreatedHandler, userJoinedCompanyHandler);
    }

    private String envelope(String eventType, Object payload) {
        String payloadJson = payload instanceof String raw ? raw : objectMapper.writeValueAsString(payload);
        return objectMapper.writeValueAsString(new EventWrapper(eventType, payloadJson));
    }

    @Test
    void shouldDelegateClassCreatedToHandler() {
        ClassCreatedEvent event = new ClassCreatedEvent(UUID.randomUUID(), "Turma A", UUID.randomUUID());

        consumer.consume(envelope("CLASS_CREATED", event));

        verify(classCreatedHandler).handleClassCreated(event);
        verifyNoInteractions(userJoinedCompanyHandler);
    }

    @Test
    void shouldDelegateUserJoinedCompanyToHandler() {
        UserJoinedCompanyEvent event = new UserJoinedCompanyEvent(UUID.randomUUID(), UUID.randomUUID());

        consumer.consume(envelope("USER_JOINED_COMPANY", event));

        verify(userJoinedCompanyHandler).handleUserJoinedCompany(event);
        verifyNoInteractions(classCreatedHandler);
    }

    @Test
    void shouldRejectUnknownEventTypeWithoutRetry() {
        String message = envelope("SOMETHING_ELSE", "{}");

        assertThrows(NonRetryableMessageException.class, () -> consumer.consume(message));
        verifyNoInteractions(classCreatedHandler, userJoinedCompanyHandler);
    }

    @Test
    void shouldRejectMissingEventTypeWithoutRetry() {
        String message = envelope(null, "{}");

        assertThrows(NonRetryableMessageException.class, () -> consumer.consume(message));
    }

    @Test
    void shouldRejectMalformedEnvelopeWithoutRetry() {
        assertThrows(NonRetryableMessageException.class, () -> consumer.consume("isto não é json"));
    }

    @Test
    void shouldRejectMalformedPayloadWithoutRetry() {
        String message = envelope("CLASS_CREATED", "{quebrado");

        assertThrows(NonRetryableMessageException.class, () -> consumer.consume(message));
        verifyNoInteractions(classCreatedHandler);
    }

    @Test
    void shouldRejectMissingPayloadWithoutRetry() {
        String message = objectMapper.writeValueAsString(new EventWrapper("CLASS_CREATED", null));

        assertThrows(NonRetryableMessageException.class, () -> consumer.consume(message));
    }

    @Test
    void shouldPropagateHandlerFailureSoItCanBeRetried() {
        ClassCreatedEvent event = new ClassCreatedEvent(UUID.randomUUID(), "Turma A", UUID.randomUUID());
        IllegalStateException failure = new IllegalStateException("banco indisponível");
        doThrow(failure).when(classCreatedHandler).handleClassCreated(event);

        IllegalStateException thrown = assertThrows(
                IllegalStateException.class,
                () -> consumer.consume(envelope("CLASS_CREATED", event))
        );
        assertSame(failure, thrown);
    }
}
