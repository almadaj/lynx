package com.schoolar.lynx.notification.messaging.consumer;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.EventWrapper;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.exception.NonRetryableMessageException;
import com.schoolar.lynx.notification.application.handler.ClassCreatedHandler;
import com.schoolar.lynx.notification.application.handler.UserJoinedCompanyHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class ClassCreatedConsumer {

    private final ObjectMapper objectMapper;
    private final ClassCreatedHandler classCreatedHandler;
    private final UserJoinedCompanyHandler userJoinedCompanyHandler;

    public ClassCreatedConsumer(
            ObjectMapper objectMapper,
            ClassCreatedHandler classCreatedHandler,
            UserJoinedCompanyHandler userJoinedCompanyHandler
    ) {
        this.objectMapper = objectMapper;
        this.classCreatedHandler = classCreatedHandler;
        this.userJoinedCompanyHandler = userJoinedCompanyHandler;
    }

    @RabbitListener(queues = RabbitMQConfig.STUDY_QUEUE)
    public void consume(String message) {
        EventWrapper envelope = read(message, EventWrapper.class);
        String eventType = envelope == null ? null : envelope.eventType();

        switch (eventType) {
            case "CLASS_CREATED" -> classCreatedHandler.handleClassCreated(
                    read(envelope.payload(), ClassCreatedEvent.class)
            );

            case "USER_JOINED_COMPANY", "STUDENT_JOINED_COMPANY" ->
                    userJoinedCompanyHandler.handleUserJoinedCompany(
                            read(envelope.payload(), UserJoinedCompanyEvent.class)
                    );

            case null, default -> throw new NonRetryableMessageException(
                    "Tipo de evento desconhecido: " + eventType
            );
        }
    }

    private <T> T read(String json, Class<T> type) {
        if (json == null) {
            throw new NonRetryableMessageException("Mensagem sem conteúdo para " + type.getSimpleName());
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (JacksonException e) {
            throw new NonRetryableMessageException(
                    "Mensagem malformada para " + type.getSimpleName(), e
            );
        }
    }
}