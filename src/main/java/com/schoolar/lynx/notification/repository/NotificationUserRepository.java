package com.schoolar.lynx.notification.repository;

import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NotificationUserRepository extends JpaRepository<NotificationUser, UUID> {

    @Query(
            value = """
                    select new com.schoolar.lynx.notification.dto.NotificationResponse(
                        nu.id, n.title, n.message, n.type, n.createdAt, nu.readAt, n.referenceId
                    )
                    from NotificationUser nu
                    join nu.notification n
                    where nu.user.id = :userId
                      and (:unreadOnly = false or nu.readAt is null)
                    order by n.createdAt desc, nu.id
                    """,
            countQuery = """
                    select count(nu)
                    from NotificationUser nu
                    where nu.user.id = :userId
                      and (:unreadOnly = false or nu.readAt is null)
                    """
    )
    Page<NotificationResponse> findPageByUserId(
            @Param("userId") UUID userId,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable
    );

    long countByUserId(UUID userId);

    long countByUserIdAndReadAtIsNull(UUID userId);

    Optional<NotificationUser> findByIdAndUserId(
            UUID notificationId,
            UUID userId
    );
}
