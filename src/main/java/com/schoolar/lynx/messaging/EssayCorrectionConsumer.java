package com.schoolar.lynx.messaging;

import com.schoolar.lynx.config.RabbitMQConfig;
import com.schoolar.lynx.domain.event.essay.EssayCorrectionRequestedEvent;
import com.schoolar.lynx.exception.NonRetryableMessageException;
import com.schoolar.lynx.service.EssayCorrectionProcessor;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Fila própria para a correção: cada mensagem pode levar dezenas de segundos na IA e não deve
 * atrasar as notificações da fila de estudo.
 */
@Component
@RequiredArgsConstructor
public class EssayCorrectionConsumer {

    private final ObjectMapper objectMapper;
    private final EssayCorrectionProcessor processor;

    @RabbitListener(
            queues = RabbitMQConfig.ESSAY_CORRECTION_QUEUE,
            concurrency = "${essay.correction.consumers:2}"
    )
    public void consume(String message) {
        processor.process(read(message).correctionId());
    }

    private EssayCorrectionRequestedEvent read(String message) {
        if (message == null) {
            throw new NonRetryableMessageException("Mensagem sem conteúdo para EssayCorrectionRequestedEvent");
        }
        try {
            EssayCorrectionRequestedEvent event = objectMapper.readValue(message, EssayCorrectionRequestedEvent.class);
            if (event == null || event.correctionId() == null) {
                throw new NonRetryableMessageException("Pedido de correção sem o id da tentativa");
            }
            return event;
        } catch (JacksonException e) {
            throw new NonRetryableMessageException("Mensagem malformada para EssayCorrectionRequestedEvent", e);
        }
    }
}
