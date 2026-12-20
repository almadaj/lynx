package com.schoolar.lynx.notification.messaging.consumer;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.EventWrapper;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.notification.application.handler.ClassCreatedHandler;
import com.schoolar.lynx.notification.application.handler.UserJoinedCompanyHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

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
    public void consume(String message) throws IOException {
        EventWrapper envelope =
                objectMapper.readValue(message, EventWrapper.class);

        switch (envelope.eventType()) {
            case "CLASS_CREATED" -> {
                ClassCreatedEvent event =
                        objectMapper.readValue(
                                envelope.payload(),
                                ClassCreatedEvent.class
                        );

                classCreatedHandler.handleClassCreated(event);
            }

            case "USER_JOINED_COMPANY", "STUDENT_JOINED_COMPANY" -> {
                UserJoinedCompanyEvent event =
                        objectMapper.readValue(
                                envelope.payload(),
                                UserJoinedCompanyEvent.class
                        );

                userJoinedCompanyHandler.handleUserJoinedCompany(event);
            }

            default -> throw new IllegalArgumentException(
                    "Tipo de evento desconhecido: " + envelope.eventType()
            );
        }
    }
}