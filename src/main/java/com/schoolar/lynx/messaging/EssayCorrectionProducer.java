package com.schoolar.lynx.messaging;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.essay.EssayCorrectionRequestedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class EssayCorrectionProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public void publish(UUID correctionId) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ESSAY_CORRECTION_QUEUE,
                    objectMapper.writeValueAsString(new EssayCorrectionRequestedEvent(correctionId))
            );
        } catch (JacksonException e) {
            throw new IllegalStateException("Erro ao serializar o pedido de correção da redação", e);
        }
    }
}
