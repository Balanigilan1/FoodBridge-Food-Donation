package com.foodbridge.repo;

import com.foodbridge.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Database access for in-app notifications.
 *
 * Every read operation that is intended for a signed-in user is scoped by
 * recipientId so that users can only retrieve or update their own notifications.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * Used by NotificationService to prevent the same notification event
     * from being inserted more than once for the same recipient.
     */
    boolean existsByRecipientIdAndEventKey(Long recipientId, String eventKey);

    /**
     * Returns all notifications belonging to one user, newest first.
     */
    List<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);

    /**
     * Returns only unread notifications belonging to one user, newest first.
     */
    List<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDesc(
            Long recipientId
    );

    /**
     * Counts unread notifications for the notification-bell badge.
     */
    long countByRecipientIdAndReadFalse(Long recipientId);

    /**
     * Finds a notification only when it belongs to the supplied recipient.
     * The controller can use this to prevent one user from marking another
     * user's notification as read.
     */
    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

 // Role-specific notification queries

    List<Notification> findByRecipientIdAndTypeInOrderByCreatedAtDesc(
            Long recipientId,
            List<String> types
    );

    List<Notification> findByRecipientIdAndTypeInAndReadFalseOrderByCreatedAtDesc(
            Long recipientId,
            List<String> types
    );

    long countByRecipientIdAndTypeInAndReadFalse(
            Long recipientId,
            List<String> types
    );

    Optional<Notification> findByIdAndRecipientIdAndTypeIn(
            Long id,
            Long recipientId,
            List<String> types
    );
}
