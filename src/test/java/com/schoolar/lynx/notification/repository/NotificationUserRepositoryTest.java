package com.schoolar.lynx.notification.repository;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Roda contra o PostgreSQL do perfil de teste; cada teste é revertido ao final.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class NotificationUserRepositoryTest {

    @Autowired
    private NotificationUserRepository repository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private User user;
    private User otherUser;
    private Company company;

    @BeforeEach
    void setUp() {
        user = persistUser();
        otherUser = persistUser();
        company = entityManager.persist(Company.builder()
                .publicName("Escola Teste")
                .companyName("Escola Teste LTDA")
                .email(unique("escola") + "@test.local")
                .cnpj(unique("cnpj"))
                .isActive(true)
                .build());
    }

    private String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private User persistUser() {
        return entityManager.persist(User.builder()
                .name("Usuário Teste")
                .email(unique("user") + "@test.local")
                .password("hash")
                .isActive(true)
                .build());
    }

    private NotificationUser deliver(User recipient, String title, LocalDateTime readAt) {
        Notification notification = entityManager.persist(Notification.builder()
                .company(company)
                .type(EventType.CLASS_CREATED)
                .title(title)
                .message("mensagem " + title)
                .build());
        return entityManager.persist(NotificationUser.builder()
                .notification(notification)
                .user(recipient)
                .readAt(readAt)
                .build());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void shouldReturnOnlyTheUsersNotificationsNewestFirst() throws InterruptedException {
        deliver(user, "primeira", null);
        Thread.sleep(5);
        deliver(user, "segunda", null);
        Thread.sleep(5);
        NotificationUser newest = deliver(user, "terceira", null);
        deliver(otherUser, "de outro usuário", null);
        flushAndClear();

        Page<NotificationResponse> page = repository.findPageByUserId(user.getId(), false, PageRequest.of(0, 10));

        assertEquals(3, page.getTotalElements());
        assertEquals(
                List.of("terceira", "segunda", "primeira"),
                page.getContent().stream().map(NotificationResponse::getTitle).toList()
        );
        assertEquals(newest.getId(), page.getContent().getFirst().getId());
    }

    @Test
    void shouldPaginate() {
        for (int i = 0; i < 5; i++) {
            deliver(user, "n" + i, null);
        }
        flushAndClear();

        Page<NotificationResponse> secondPage = repository.findPageByUserId(user.getId(), false, PageRequest.of(1, 2));

        assertEquals(5, secondPage.getTotalElements());
        assertEquals(3, secondPage.getTotalPages());
        assertEquals(2, secondPage.getContent().size());
    }

    @Test
    void shouldFilterUnreadOnly() {
        deliver(user, "lida", LocalDateTime.now());
        deliver(user, "não lida", null);
        flushAndClear();

        Page<NotificationResponse> page = repository.findPageByUserId(user.getId(), true, PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        assertEquals("não lida", page.getContent().getFirst().getTitle());
    }

    @Test
    void shouldLoadPageWithoutNPlusOneQueries() {
        for (int i = 0; i < 6; i++) {
            deliver(user, "n" + i, null);
        }
        flushAndClear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        repository.findPageByUserId(user.getId(), false, PageRequest.of(0, 3));

        assertEquals(2, statistics.getPrepareStatementCount(), "uma query para a página e uma para o count");
    }

    @Test
    void shouldCountTotalAndUnread() {
        deliver(user, "lida", LocalDateTime.now());
        deliver(user, "não lida 1", null);
        deliver(user, "não lida 2", null);
        deliver(otherUser, "de outro usuário", null);
        flushAndClear();

        assertEquals(3, repository.countByUserId(user.getId()));
        assertEquals(2, repository.countByUserIdAndReadAtIsNull(user.getId()));
    }
}
