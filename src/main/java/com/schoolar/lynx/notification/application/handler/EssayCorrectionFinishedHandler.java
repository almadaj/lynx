package com.schoolar.lynx.notification.application.handler;

import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.model.EssayCorrection;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.domain.mapper.NotificationMapper;
import com.schoolar.lynx.notification.event.NotificationCreatedForUserEvent;
import com.schoolar.lynx.notification.repository.NotificationRepository;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avisa o aluno quando a correção da IA termina, com sucesso ou falha.
 * A notificação leva o id da tentativa em referenceId, para o front abrir o resultado.
 */
@Service
@RequiredArgsConstructor
public class EssayCorrectionFinishedHandler {

    // A mensagem tem 300 caracteres; o título do texto de base é cortado para caber.
    private static final int MAX_TITLE_IN_MESSAGE = 120;

    private final NotificationRepository notificationRepository;
    private final NotificationUserRepository notificationUserRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void notifyStudent(EssayCorrection correction) {
        boolean completed = correction.getAiStatus() == EssayAiStatus.COMPLETED;
        String title = shorten(correction.getBaseText().getTitle());

        Notification notification = notificationRepository.saveAndFlush(Notification.builder()
                .company(correction.getCompany())
                .type(completed ? EventType.ESSAY_CORRECTION_COMPLETED : EventType.ESSAY_CORRECTION_FAILED)
                .title(completed ? "Redação corrigida" : "Não foi possível corrigir sua redação")
                .message(completed
                        ? "A correção da sua redação \"" + title + "\" está pronta."
                        : "A IA não conseguiu corrigir sua redação \"" + title + "\". Abra a tentativa para ver as opções.")
                .referenceId(correction.getId())
                .build());

        NotificationUser delivery = notificationUserRepository.save(NotificationUser.builder()
                .notification(notification)
                .user(correction.getStudent())
                .build());

        eventPublisher.publishEvent(new NotificationCreatedForUserEvent(
                correction.getStudent().getId(),
                NotificationMapper.toDTO(delivery)
        ));
    }

    private static String shorten(String title) {
        if (title == null || title.length() <= MAX_TITLE_IN_MESSAGE) {
            return title;
        }
        return title.substring(0, MAX_TITLE_IN_MESSAGE - 1) + "…";
    }
}
