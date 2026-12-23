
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    private static final List<String> DONOR_TYPES = List.of(
            "PICKUP_WINDOW_ENDED",
            "FOOD_EXPIRED",
            "REQUEST_RECEIVED",
            "REQUEST_CANCELLED",
            "PICKUP_SCHEDULE_CONFIRMED",
            "PICKUP_OTP_REQUESTED",
            "DONATION_COMPLETED",
            "PICKUP_RESCHEDULED"
    );

    private static final List<String> RECEIVER_TYPES = List.of(
            "REQUEST_APPROVED",
            "REQUEST_REJECTED",
            "PICKUP_OTP_GENERATED"
    );

    public NotificationController(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public record NotificationResponse(
            Long id,
            Long donationId,
            Long foodRequestId,
            String type,
            String title,
            String message,
            boolean read,
            LocalDateTime createdAt
    ) {}

    public record UnreadCountResponse(long unreadCount) {}

    public record MessageResponse(String message) {}

    private List<String> getTypesForMode(String mode) {

        if (mode == null || mode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Notification mode is required"
            );
        }

        return switch (mode.trim().toUpperCase(Locale.ROOT)) {
            case "DONOR" -> DONOR_TYPES;
            case "RECEIVER" -> RECEIVER_TYPES;
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid notification mode"
            );
        };
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @RequestParam String mode,
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);
        List<String> types = getTypesForMode(mode);

        List<NotificationResponse> notifications =
                notificationRepository
                        .findByRecipientIdAndTypeInOrderByCreatedAtDesc(
                                recipient.getId(), types
                        )
                        .stream()
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            @RequestParam String mode,
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);
        List<String> types = getTypesForMode(mode);

        long count = notificationRepository
                .countByRecipientIdAndTypeInAndReadFalse(
                        recipient.getId(), types
                );

        return ResponseEntity.ok(new UnreadCountResponse(count));
    }

    @PatchMapping("/{id}/read")
    @Transactional
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id,
            @RequestParam String mode,
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);
        List<String> types = getTypesForMode(mode);

        Notification notification = notificationRepository
                .findByIdAndRecipientIdAndTypeIn(
                        id, recipient.getId(), types
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found in the selected mode"
                ));

        notification.setRead(true);

        return ResponseEntity.ok(toResponse(
                notificationRepository.save(notification)
        ));
    }

    @PatchMapping("/read-all")
    @Transactional
    public ResponseEntity<MessageResponse> markAllAsRead(
            @RequestParam String mode,
            @AuthenticationPrincipal UserDetails principal) {

        User recipient = getAuthenticatedUser(principal);
        List<String> types = getTypesForMode(mode);

        List<Notification> unread = notificationRepository
                .findByRecipientIdAndTypeInAndReadFalseOrderByCreatedAtDesc(
                        recipient.getId(), types
                );

        if (!unread.isEmpty()) {
            unread.forEach(notification -> notification.setRead(true));
            notificationRepository.saveAll(unread);
        }

        return ResponseEntity.ok(
                new MessageResponse(
                        "All " + mode.toLowerCase(Locale.ROOT)
                                + " notifications marked as read"
                )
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
