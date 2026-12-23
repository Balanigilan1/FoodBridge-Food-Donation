package com.foodbridge.service;

import com.foodbridge.model.Donation;
import com.foodbridge.model.FoodRequest;
import com.foodbridge.model.Notification;
import com.foodbridge.model.User;
import com.foodbridge.repo.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Creates persistent in-app notifications for FoodBridge users.
 *
 * Notification records are stored in the database and will be exposed by
 * NotificationController. This service intentionally does not send email:
 * in-app notifications are the required baseline and do not depend on SMTP.
 *
 * File 12 (Notification.java) and File 13 (NotificationRepository.java)
 * provide the entity and repository used here.
 */
@Service
public class NotificationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    public static final String PICKUP_WINDOW_ENDED = "PICKUP_WINDOW_ENDED";
    public static final String FOOD_EXPIRED = "FOOD_EXPIRED";
    public static final String REQUEST_RECEIVED = "REQUEST_RECEIVED";
    public static final String REQUEST_APPROVED = "REQUEST_APPROVED";
    public static final String REQUEST_REJECTED = "REQUEST_REJECTED";
    public static final String REQUEST_CANCELLED = "REQUEST_CANCELLED";
    public static final String PICKUP_SCHEDULE_CONFIRMED =
            "PICKUP_SCHEDULE_CONFIRMED";
    public static final String PICKUP_OTP_GENERATED = "PICKUP_OTP_GENERATED";
    public static final String DONATION_COMPLETED = "DONATION_COMPLETED";
    public static final String PICKUP_RESCHEDULED = "PICKUP_RESCHEDULED";

    private final NotificationRepository notificationRepository;

    public NotificationService(
            NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Notify the donor that the current pickup window has ended.
     *
     * The event key includes the pickup schedule version. Therefore, a later
     * successful reschedule can produce a new pickup-ended notification,
     * while repeated scheduler calls for the same window do not create
     * duplicates.
     */
    @Transactional
    public void notifyPickupWindowEnded(Donation donation) {

        if (donation == null || donation.getDonor() == null) {
            return;
        }

        String eventKey = PICKUP_WINDOW_ENDED + ":"
                + donation.getId() + ":"
                + pickupScheduleVersion(donation);

        createOnce(
                donation.getDonor(),
                donation,
                null,
                PICKUP_WINDOW_ENDED,
                "Pickup time ended",
                "The pickup window for \"" + safeTitle(donation)
                        + "\" has ended. The food has not reached its final "
                        + "expiry date yet. You can reschedule the pickup "
                        + "start and end times before the food expires.",
                eventKey
        );
    }

    /**
     * Notify the donor when the food expiry date has completely passed.
     */
    @Transactional
    public void notifyFoodExpired(Donation donation) {

        if (donation == null || donation.getDonor() == null) {
            return;
        }

        createOnce(
                donation.getDonor(),
                donation,
                null,
                FOOD_EXPIRED,
                "Food donation expired",
                "The food expiry date for \"" + safeTitle(donation)
                        + "\" has passed. This donation is now permanently "
                        + "unavailable and cannot be rescheduled.",
                FOOD_EXPIRED + ":" + donation.getId()
        );
    }

    /**
     * Notify the donor that a receiver has requested the donation.
     */
    @Transactional
    public void notifyRequestReceived(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();
        User receiver = request.getReceiver();

        createOnce(
                donation.getDonor(),
                donation,
                request,
                REQUEST_RECEIVED,
                "New food request",
                receiver.getFullName() + " has requested your donation \""
                        + safeTitle(donation) + "\".",
                REQUEST_RECEIVED + ":" + request.getId()
        );
    }

    /**
     * Notify the receiver after the donor approves the request.
     */
    @Transactional
    public void notifyRequestApproved(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();

        createOnce(
                request.getReceiver(),
                donation,
                request,
                REQUEST_APPROVED,
                "Your food request was approved",
                "Your request for \"" + safeTitle(donation)
                        + "\" was approved. Please confirm your pickup schedule.",
                REQUEST_APPROVED + ":" + request.getId()
        );
    }

    /**
     * Notify the receiver after the donor rejects the request.
     */
    @Transactional
    public void notifyRequestRejected(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();

        createOnce(
                request.getReceiver(),
                donation,
                request,
                REQUEST_REJECTED,
                "Your food request was rejected",
                "The donor rejected your request for \""
                        + safeTitle(donation) + "\".",
                REQUEST_REJECTED + ":" + request.getId()
        );
    }

    /**
     * Notify the donor when the receiver cancels a request.
     */
    @Transactional
    public void notifyRequestCancelled(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();

        createOnce(
                donation.getDonor(),
                donation,
                request,
                REQUEST_CANCELLED,
                "Food request cancelled",
                request.getReceiver().getFullName()
                        + " cancelled the request for \""
                        + safeTitle(donation) + "\".",
                REQUEST_CANCELLED + ":" + request.getId()
        );
    }

    /**
     * Notify the donor after the receiver confirms the pickup appointment.
     */
    @Transactional
    public void notifyPickupScheduleConfirmed(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();
        String appointment = request.getPickupScheduledDate() == null
                || request.getPickupScheduledTime() == null
                ? "the pickup schedule"
                : request.getPickupScheduledDate() + " at "
                        + request.getPickupScheduledTime();

        createOnce(
                donation.getDonor(),
                donation,
                request,
                PICKUP_SCHEDULE_CONFIRMED,
                "Pickup schedule confirmed",
                request.getReceiver().getFullName()
                        + " confirmed " + appointment + " for \""
                        + safeTitle(donation)
                        + "\". You can now generate the pickup OTP.",
                PICKUP_SCHEDULE_CONFIRMED + ":" + request.getId()
        );
    }

    /**
     * Notify the receiver after the donor generates a pickup OTP.
     * The OTP itself is never included in the notification.
     */
    @Transactional
    public void notifyPickupOtpGenerated(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();
        String otpVersion = request.getOtpExpiryTime() == null
                ? "unknown"
                : request.getOtpExpiryTime().toString();

        createOnce(
                request.getReceiver(),
                donation,
                request,
                PICKUP_OTP_GENERATED,
                "Pickup OTP is ready",
                "The donor generated your pickup OTP for \""
                        + safeTitle(donation)
                        + "\". Open your request to view it. The OTP is time-limited.",
                PICKUP_OTP_GENERATED + ":" + request.getId()
                        + ":" + otpVersion
        );
    }

    /**
     * Notify the donor after the receiver successfully verifies the OTP.
     */
    @Transactional
    public void notifyDonationCompleted(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();

        createOnce(
                donation.getDonor(),
                donation,
                request,
                DONATION_COMPLETED,
                "Donation completed",
                request.getReceiver().getFullName()
                        + " completed pickup for \""
                        + safeTitle(donation) + "\". Thank you for donating.",
                DONATION_COMPLETED + ":" + request.getId()
        );
    }

    /**
     * Notify the donor that the pickup schedule was successfully rescheduled.
     */
    @Transactional
    public void notifyPickupRescheduled(Donation donation) {

        if (donation == null || donation.getDonor() == null) {
            return;
        }

        String version = pickupScheduleVersion(donation);

        createOnce(
                donation.getDonor(),
                donation,
                null,
                PICKUP_RESCHEDULED,
                "Pickup schedule updated",
                "The pickup schedule for \"" + safeTitle(donation)
                        + "\" was updated successfully. The donation is "
                        + "available again to eligible receivers until the "
                        + "new pickup end time or final food expiry.",
                PICKUP_RESCHEDULED + ":" + donation.getId() + ":" + version
        );
    }

    private void createOnce(
            User recipient,
            Donation donation,
            FoodRequest request,
            String type,
            String title,
            String message,
            String eventKey) {

        if (recipient == null || recipient.getId() == null) {
            return;
        }

        if (notificationRepository.existsByRecipientIdAndEventKey(
                recipient.getId(),
                eventKey)) {
            return;
        }

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setDonation(donation);
        notification.setFoodRequest(request);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setEventKey(eventKey);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now(BUSINESS_ZONE));

        notificationRepository.save(notification);
    }

    private boolean hasRequestParties(FoodRequest request) {
        return request != null
                && request.getId() != null
                && request.getDonation() != null
                && request.getDonation().getDonor() != null
                && request.getReceiver() != null;
    }

    private String safeTitle(Donation donation) {
        String title = donation.getTitle();
        return title == null || title.isBlank()
                ? "your food donation"
                : title;
    }

    private String pickupScheduleVersion(Donation donation) {
        if (donation.getPickupScheduleUpdatedAt() != null) {
            return donation.getPickupScheduleUpdatedAt().toString();
        }

        return String.valueOf(donation.getPickupAvailableDate())
                + ":" + donation.getPickupStartTime()
                + ":" + donation.getExpiryDate()
                + ":" + donation.getPickupEndTime();
    }

    @Transactional
    public void notifyPickupOtpRequested(FoodRequest request) {

        if (!hasRequestParties(request)) {
            return;
        }

        Donation donation = request.getDonation();

        String otpVersion = request.getOtpExpiryTime() == null
                ? "unknown"
                : request.getOtpExpiryTime().toString();

        createOnce(
                donation.getDonor(),
                donation,
                request,
                "PICKUP_OTP_REQUESTED",
                "Receiver requested pickup OTP",
                request.getReceiver().getFullName()
                        + " is requesting the pickup OTP for \""
                        + safeTitle(donation) + "\".",
                "PICKUP_OTP_REQUESTED:" + request.getId()
                        + ":" + otpVersion
        );
    }
}
