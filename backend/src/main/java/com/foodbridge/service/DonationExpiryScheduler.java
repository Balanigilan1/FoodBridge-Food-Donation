package com.foodbridge.service;

import com.foodbridge.model.Donation;
import com.foodbridge.model.FoodRequest;
import com.foodbridge.model.RequestStatus;
import com.foodbridge.repo.DonationRepository;
import com.foodbridge.repo.FoodRequestRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Permanently expires donations after their food expiry date has finished.
 *
 * Pickup-window expiry is handled separately by
 * RequestService.expirePickupRequests(). This scheduler handles only the
 * final food-expiry boundary.
 */
@Component
public class DonationExpiryScheduler {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final List<RequestStatus> ACTIVE_REQUEST_STATUSES =
            List.of(
                    RequestStatus.PENDING,
                    RequestStatus.APPROVED
            );

    private final DonationRepository donationRepository;
    private final FoodRequestRepository foodRequestRepository;
    private final NotificationService notificationService;

    public DonationExpiryScheduler(
            DonationRepository donationRepository,
            FoodRequestRepository foodRequestRepository,
            NotificationService notificationService) {

        this.donationRepository = donationRepository;
        this.foodRequestRepository = foodRequestRepository;
        this.notificationService = notificationService;
    }

    /**
     * Runs once per minute.
     *
     * expiryDate remains valid for the whole calendar day. A donation is
     * permanently expired when the next day begins. Querying expiryDate
     * strictly before today's date implements that boundary without
     * prematurely expiring food during its stated expiry date.
     */
    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void expireDonationsPastFoodExpiryDate() {

        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        List<Donation> expiredDonations =
                donationRepository.findByExpiredFalseAndExpiryDateBefore(today);

        for (Donation donation : expiredDonations) {

            // Do not make completed requests active or rewrite their history.
            // Only pending/approved requests are automatically expired.
            List<FoodRequest> activeRequests =
                    foodRequestRepository.findByDonationIdAndStatusIn(
                            donation.getId(),
                            ACTIVE_REQUEST_STATUSES
                    );

            for (FoodRequest request : activeRequests) {

                request.setStatus(RequestStatus.PICKUP_EXPIRED);

                // Invalidate any OTP associated with an unfinished request.
                request.setPickupOtpHash(null);
                request.setPickupOtpEncrypted(null);
                request.setOtpExpiryTime(null);

                foodRequestRepository.save(request);
            }

            // Food expiry is permanent: this donation cannot be reopened
            // by cancellation or pickup rescheduling.
            donation.setExpired(true);
            donation.setAvailable(false);

            Donation savedDonation = donationRepository.save(donation);

            // Notify the donor once when the food permanently expires.
            // NotificationService uses a stable event key to avoid duplicates.
            notificationService.notifyFoodExpired(savedDonation);
        }
    }
}
