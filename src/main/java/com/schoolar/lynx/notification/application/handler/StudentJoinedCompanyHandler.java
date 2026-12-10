
package com.schoolar.lynx.notification.application.handler;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.event.userCompany.StudentJoinedCompanyEvent;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.notification.event.NotificationCreatedForUserEvent;
import com.schoolar.lynx.notification.repository.NotificationRepository;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentJoinedCompanyHandler {

    private final CompanyRepository companyRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationUserRepository notificationUserRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StudentJoinedCompanyHandler(
            CompanyRepository companyRepository,
            NotificationRepository notificationRepository,
            NotificationUserRepository notificationUserRepository,
            UserCompanyRepository userCompanyRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.companyRepository = companyRepository;
        this.notificationRepository = notificationRepository;
        this.notificationUserRepository = notificationUserRepository;
        this.userCompanyRepository = userCompanyRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void handleStudentJoinedCompany(StudentJoinedCompanyEvent event) {
        Company company = companyRepository.findById(event.companyId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Instituição não encontrada")
                );

        List<UserCompany> recipients =
                userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(
                        event.companyId(),
                        List.of(Role.HEADTEACHER)
                );

        if (recipients.isEmpty()) {
            return;
        }

        Notification notification = Notification.builder()
                .company(company)
                .type(EventType.STUDENT_JOINED_COMPANY)
                .title("Novo aluno na instituição")
                .message("Um novo aluno acabou de entrar na instituição.")
                .build();

        Notification savedNotification =
                notificationRepository.saveAndFlush(notification);

        List<NotificationUser> deliveries = recipients.stream()
                .map(recipient -> NotificationUser.builder()
                        .notification(savedNotification)
                        .user(recipient.getUser())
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
                    delivery.getReadAt()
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
