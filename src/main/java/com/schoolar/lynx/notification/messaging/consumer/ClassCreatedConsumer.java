package com.schoolar.lynx.notification.messaging.consumer;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.EventWrapper;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.domain.event.userCompany.StudentJoinedCompanyEvent;
import com.schoolar.lynx.notification.application.handler.ClassCreatedHandler;
import com.schoolar.lynx.notification.application.handler.StudentJoinedCompanyHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

@Component
public class ClassCreatedConsumer {

    private final ObjectMapper objectMapper;
    private final ClassCreatedHandler classCreatedHandler;
    private final StudentJoinedCompanyHandler studentJoinedCompanyHandler;

    public ClassCreatedConsumer(
            ObjectMapper objectMapper,
            ClassCreatedHandler classCreatedHandler,
            StudentJoinedCompanyHandler studentJoinedCompanyHandler
    ) {
        this.objectMapper = objectMapper;
        this.classCreatedHandler = classCreatedHandler;
        this.studentJoinedCompanyHandler = studentJoinedCompanyHandler;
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

            case "STUDENT_JOINED_COMPANY" -> {
                StudentJoinedCompanyEvent event =
                        objectMapper.readValue(
                                envelope.payload(),
                                StudentJoinedCompanyEvent.class
                        );

                studentJoinedCompanyHandler.handleStudentJoinedCompany(event);
            }

            default -> throw new IllegalArgumentException(
                    "Tipo de evento desconhecido: " + envelope.eventType()
            );
        }
    }
}