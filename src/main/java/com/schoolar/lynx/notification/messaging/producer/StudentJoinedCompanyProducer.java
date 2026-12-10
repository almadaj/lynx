package com.schoolar.lynx.notification.messaging.producer;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.EventWrapper;
import com.schoolar.lynx.domain.event.userCompany.StudentJoinedCompanyEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class StudentJoinedCompanyProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public StudentJoinedCompanyProducer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(StudentJoinedCompanyEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);

            EventWrapper envelope = new EventWrapper(
                    "STUDENT_JOINED_COMPANY",
                    payload
            );

            String message = objectMapper.writeValueAsString(envelope);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.STUDY_QUEUE,
                    message
            );

        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Erro ao serializar o evento de criação da turma",
                    e
            );
        }
    }
}