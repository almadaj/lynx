package com.schoolar.lynx.notification.application.handler;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.notification.event.NotificationCreatedForUserEvent;
import com.schoolar.lynx.notification.repository.NotificationRepository;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserJoinedCompanyHandlerTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationUserRepository notificationUserRepository;
    @Mock
    private UserCompanyRepository userCompanyRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserJoinedCompanyHandler handler;

    private Company company;
    private User student;
    private User headteacher;
    private User principal;
    private UserJoinedCompanyEvent event;

    @BeforeEach
    void setup() {
        company = new Company();
        company.setId(UUID.randomUUID());
        company.setPublicName("Sample School");

        student = user("John Doe");
        headteacher = user("Head Teacher");
        principal = user("Principal");

        event = new UserJoinedCompanyEvent(student.getId(), company.getId());
    }

    @Test
    void shouldNotifyStaffWithStudentNameAndWelcomeStudent() {
        mockLookups();
        when(userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(
                company.getId(),
                List.of(Role.HEADTEACHER, Role.PRINCIPAL, Role.ADMIN)
        )).thenReturn(List.of(member(headteacher), member(principal)));
        mockPersistence();

        handler.handleUserJoinedCompany(event);

        ArgumentCaptor<Notification> notificationCaptor =
                ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).saveAndFlush(notificationCaptor.capture());

        Notification staffNotification = notificationCaptor.getAllValues().get(0);
        assertEquals(EventType.USER_JOINED_COMPANY, staffNotification.getType());
        assertEquals(
                "Agora John Doe faz parte da nossa instituição! Dê boas-vindas ao novo membro.",
                staffNotification.getMessage()
        );

        Notification welcomeNotification = notificationCaptor.getAllValues().get(1);
        assertEquals(EventType.WELCOME_TO_COMPANY, welcomeNotification.getType());
        assertEquals(
                "Seja bem-vindo(a) à Sample School! Estamos felizes em ter você conosco.",
                welcomeNotification.getMessage()
        );

        ArgumentCaptor<NotificationCreatedForUserEvent> eventCaptor =
                ArgumentCaptor.forClass(NotificationCreatedForUserEvent.class);
        verify(eventPublisher, times(3)).publishEvent(eventCaptor.capture());

        List<UUID> notifiedUsers = eventCaptor.getAllValues().stream()
                .map(NotificationCreatedForUserEvent::userId)
                .toList();
        assertEquals(
                List.of(headteacher.getId(), principal.getId(), student.getId()),
                notifiedUsers
        );
    }

    @Test
    void shouldOnlyWelcomeStudentWhenThereIsNoStaff() {
        mockLookups();
        when(userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(any(), anyList()))
                .thenReturn(List.of());
        mockPersistence();

        handler.handleUserJoinedCompany(event);

        ArgumentCaptor<Notification> notificationCaptor =
                ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).saveAndFlush(notificationCaptor.capture());
        assertEquals(EventType.WELCOME_TO_COMPANY, notificationCaptor.getValue().getType());

        ArgumentCaptor<NotificationCreatedForUserEvent> eventCaptor =
                ArgumentCaptor.forClass(NotificationCreatedForUserEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(student.getId(), eventCaptor.getValue().userId());
    }

    @Test
    void shouldNotNotifyNewStaffMemberAboutTheirOwnJoin() {
        event = new UserJoinedCompanyEvent(headteacher.getId(), company.getId());
        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(userRepository.findById(headteacher.getId())).thenReturn(Optional.of(headteacher));
        when(userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(any(), anyList()))
                .thenReturn(List.of(member(headteacher), member(principal)));
        mockPersistence();

        handler.handleUserJoinedCompany(event);

        ArgumentCaptor<NotificationCreatedForUserEvent> eventCaptor =
                ArgumentCaptor.forClass(NotificationCreatedForUserEvent.class);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());

        assertEquals(principal.getId(), eventCaptor.getAllValues().get(0).userId());
        assertEquals(EventType.USER_JOINED_COMPANY,
                eventCaptor.getAllValues().get(0).notification().getType());
        assertEquals(headteacher.getId(), eventCaptor.getAllValues().get(1).userId());
        assertEquals(EventType.WELCOME_TO_COMPANY,
                eventCaptor.getAllValues().get(1).notification().getType());
    }

    @Test
    void shouldThrowWhenCompanyNotFound() {
        when(companyRepository.findById(company.getId())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> handler.handleUserJoinedCompany(event));

        verifyNoInteractions(notificationRepository, notificationUserRepository, eventPublisher);
    }

    @Test
    void shouldThrowWhenUserNotFound() {
        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(userRepository.findById(student.getId())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> handler.handleUserJoinedCompany(event));

        verifyNoInteractions(notificationRepository, notificationUserRepository, eventPublisher);
    }

    private void mockLookups() {
        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(userRepository.findById(student.getId())).thenReturn(Optional.of(student));
    }

    @SuppressWarnings("unchecked")
    private void mockPersistence() {
        when(notificationRepository.saveAndFlush(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(notificationUserRepository.saveAll(anyList()))
                .thenAnswer(invocation -> {
                    List<NotificationUser> deliveries = invocation.getArgument(0);
                    deliveries.forEach(delivery -> delivery.setId(UUID.randomUUID()));
                    return deliveries;
                });
    }

    private User user(String name) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setName(name);
        return user;
    }

    private UserCompany member(User user) {
        UserCompany userCompany = new UserCompany();
        userCompany.setUser(user);
        userCompany.setCompany(company);
        return userCompany;
    }
}
