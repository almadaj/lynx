package com.schoolar.lynx.config;

import com.schoolar.lynx.exception.NonRetryableMessageException;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.boot.amqp.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JacksonException;

@Configuration
public class RabbitMQConfig {

    public static final String STUDY_QUEUE = "lynx.study.queue";
    public static final String STUDY_DEAD_LETTER_QUEUE = "lynx.study.queue.dlq";
    public static final String ESSAY_CORRECTION_QUEUE = "lynx.essay.correction.queue";

    @Bean
    public Queue studyQueue() {
        return new Queue(STUDY_QUEUE, true);
    }

    @Bean
    public Queue studyDeadLetterQueue() {
        return new Queue(STUDY_DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Queue essayCorrectionQueue() {
        return new Queue(ESSAY_CORRECTION_QUEUE, true);
    }

    @Bean
    public MessageRecoverer studyMessageRecoverer(RabbitTemplate rabbitTemplate) {
        return new RepublishMessageRecoverer(rabbitTemplate, "", STUDY_DEAD_LETTER_QUEUE);
    }

    @Bean
    public RabbitListenerRetrySettingsCustomizer studyRetrySettingsCustomizer() {
        return settings -> settings.setExceptionPredicate(RabbitMQConfig::isRetryable);
    }

    static boolean isRetryable(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof NonRetryableMessageException
                    || current instanceof JacksonException) {
                return false;
            }
        }
        return true;
    }
}
