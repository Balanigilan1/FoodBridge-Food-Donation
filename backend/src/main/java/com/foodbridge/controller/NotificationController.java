package com.foodbridge.controller;

import com.foodbridge.model.Notification;
import com.foodbridge.model.User;
import com.foodbridge.repo.NotificationRepository;
import com.foodbridge.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Authenticated API endpoints for the signed-in user's in-app notifications.
 *
 * The recipient is resolved from the JWT-authenticated email principal. The
 * client never supplies a recipient/user ID, and notification IDs are always
 * looked up together with that recipient ID.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationController(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Lightweight response object: related entities are represented by IDs,
     * rather than serializing lazy-loaded User/Donation/FoodRequest objects.
     */
    public record NotificationResponse(
            Long id,
            Long donationId,
            Long foodRequestId,
            String type,
            String title,
            String message,
            boolean read,
            LocalDateTime createdAt
    ) {
    }

    public record UnreadCountResponse(long unreadCount) {
    }

    public record MessageResponse(String message) {
    }

    /** Returns all notifications for the signed-in user, newest first. */
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);

        List<NotificationResponse> notifications = notificationRepository
                .findByRecipientIdOrderByCreatedAtDesc(recipient.getId())
                .stream()
                .map(this::toResponse)
                .toList();

        return ResponseEntity.ok(notifications);
    }

    /** Returns the unread notification count for the notification-bell badge. */
    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);
        long count = notificationRepository
                .countByRecipientIdAndReadFalse(recipient.getId());

        return ResponseEntity.ok(new UnreadCountResponse(count));
    }

    /** Marks one notification as read, but only if it belongs to this user. */
    @PatchMapping("/{id}/read")
    @Transactional
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);

        Notification notification = notificationRepository
                .findByIdAndRecipientId(id, recipient.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        notification.setRead(true);
        Notification saved = notificationRepository.save(notification);

        return ResponseEntity.ok(toResponse(saved));
    }

    /** Marks every unread notification belonging to this user as read. */
    @PatchMapping("/read-all")
    @Transactional
    public ResponseEntity<MessageResponse> markAllAsRead(
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);

        List<Notification> unread = notificationRepository
                .findByRecipientIdAndReadFalseOrderByCreatedAtDesc(
                        recipient.getId()
                );

        if (!unread.isEmpty()) {
            unread.forEach(notification -> notification.setRead(true));
            notificationRepository.saveAll(unread);
        }

        return ResponseEntity.ok(
                new MessageResponse("All notifications marked as read")
        );
    }

    private User getAuthenticatedUser(UserDetails principal) {
        if (principal == null || principal.getUsername() == null
                || principal.getUsername().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required"
            );
        }

        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user was not found"
                ));
    }

    private NotificationResponse toResponse(Notification notification) {
        Long donationId = notification.getDonation() == null
                ? null
                : notification.getDonation().getId();

        Long foodRequestId = notification.getFoodRequest() == null
                ? null
                : notification.getFoodRequest().getId();

        return new NotificationResponse(
                notification.getId(),
                donationId,
                foodRequestId,
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
