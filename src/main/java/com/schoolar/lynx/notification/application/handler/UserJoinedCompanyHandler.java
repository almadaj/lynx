
package com.schoolar.lynx.notification.application.handler;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.notification.event.NotificationCreatedForUserEvent;
import com.schoolar.lynx.notification.repository.NotificationRepository;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserJoinedCompanyHandler {

    private static final List<Role> RECIPIENT_ROLES = List.of(
            Role.HEADTEACHER,
            Role.PRINCIPAL,
            Role.ADMIN
    );

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationUserRepository notificationUserRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final ApplicationEventPublisher eventPublisher;

    public UserJoinedCompanyHandler(
            CompanyRepository companyRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            NotificationUserRepository notificationUserRepository,
            UserCompanyRepository userCompanyRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.notificationUserRepository = notificationUserRepository;
        this.userCompanyRepository = userCompanyRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void handleUserJoinedCompany(UserJoinedCompanyEvent event) {
        Company company = companyRepository.findById(event.companyId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Instituição não encontrada")
                );

        User newMember = userRepository.findById(event.userId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Usuário não encontrado")
                );

        notifyStaff(company, newMember);
        welcomeNewMember(company, newMember);
    }

    private void notifyStaff(Company company, User newMember) {
        List<User> recipients =
                userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(
                                company.getId(),
                                RECIPIENT_ROLES
                        )
                        .stream()
                        .map(UserCompany::getUser)
                        .filter(user -> !user.getId().equals(newMember.getId()))
                        .toList();

        if (recipients.isEmpty()) {
            return;
        }

        Notification notification = Notification.builder()
                .company(company)
                .type(EventType.USER_JOINED_COMPANY)
                .title("Novo membro na instituição")
                .message("Agora " + newMember.getName()
                        + " faz parte da nossa instituição! Dê boas-vindas ao novo membro.")
                .build();

        deliver(notification, recipients);
    }

    private void welcomeNewMember(Company company, User newMember) {
        Notification notification = Notification.builder()
                .company(company)
                .type(EventType.WELCOME_TO_COMPANY)
                .title("Bem-vindo(a) à instituição!")
                .message("Seja bem-vindo(a) à " + company.getPublicName()
                        + "! Estamos felizes em ter você conosco.")
                .build();

        deliver(notification, List.of(newMember));
    }

    private void deliver(Notification notification, List<User> recipients) {
        Notification savedNotification =
                notificationRepository.saveAndFlush(notification);

        List<NotificationUser> deliveries = recipients.stream()
                .map(recipient -> NotificationUser.builder()
                        .notification(savedNotification)
                        .user(recipient)
                        .build())
                .toList();

        List<NotificationUser> savedDeliveries =
                notificationUserRepository.saveAll(deliveries);

        for (NotificationUser delivery : savedDeliveries) {
            NotificationResponse response = new NotificationResponse(
                    delivery.getId(),
                    savedNotification.getTitle(),
                    savedNotification.getMessage(),
                    savedNotification.getType(),
                    savedNotification.getCreatedAt(),
                    delivery.getReadAt(),
                    savedNotification.getReferenceId()
            );
            eventPublisher.publishEvent(
                    new NotificationCreatedForUserEvent(
                            delivery.getUser().getId(),
                            response
                    )
            );
        }
    }
}
