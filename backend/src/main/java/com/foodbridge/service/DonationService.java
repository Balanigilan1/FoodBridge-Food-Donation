
package com.foodbridge.service;

import com.foodbridge.model.Donation;
import com.foodbridge.model.FoodRequest;
import com.foodbridge.model.RequestStatus;
import com.foodbridge.repo.DonationRepository;
import com.foodbridge.repo.FoodRequestRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DonationService {

    // All donation date/time rules use India local time.
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final DonationRepository donationRepository;
    private final FoodRequestRepository foodRequestRepository;
    private final CurrentUser currentUser;
    private final NotificationService notificationService;

    public DonationService(
            DonationRepository donationRepository,
            FoodRequestRepository foodRequestRepository,
            CurrentUser currentUser,
            NotificationService notificationService) {

        this.donationRepository = donationRepository;
        this.foodRequestRepository = foodRequestRepository;
        this.currentUser = currentUser;
        this.notificationService = notificationService;
    }

    // ---------------------------------------------------------
    // RECEIVER: AVAILABLE DONATIONS
    // ---------------------------------------------------------

    public List<Map<String, Object>> getAvailableDonations(
            String city,
            Double receiverLatitude,
            Double receiverLongitude) {

        if (receiverLatitude == null || receiverLongitude == null
                || receiverLatitude < -90 || receiverLatitude > 90
                || receiverLongitude < -180 || receiverLongitude > 180) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid receiver location is required."
            );
        }

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        return donationRepository
                .findByAvailableTrueAndExpiredFalseAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(
                        LocalDate.now(BUSINESS_ZONE)
                )
                .stream()

                // Filter by city when supplied.
                .filter(donation ->
                        city == null
                        || city.isBlank()
                        || (donation.getCity() != null
                            && donation.getCity()
                                    .toLowerCase()
                                    .contains(city.toLowerCase()))
                )

                // Check pickup schedule and food expiry.
                .filter(donation -> {

                    if (donation.getPickupAvailableDate() == null
                            || donation.getPickupStartTime() == null
                            || donation.getExpiryDate() == null
                            || donation.getPickupEndTime() == null) {
                        return false;
                    }

                    LocalDateTime pickupStartDateTime =
                            donation.getPickupAvailableDate()
                                    .atTime(donation.getPickupStartTime());

                    LocalDateTime pickupEndDateTime =
                            donation.getExpiryDate()
                                    .atTime(donation.getPickupEndTime());

                    LocalDateTime foodExpiryDateTime =
                            donation.getExpiryDate()
                                    .plusDays(1)
                                    .atStartOfDay();

                    // Invalid pickup schedule.
                    if (!pickupEndDateTime.isAfter(pickupStartDateTime)) {
                        return false;
                    }

                    // Food must not have reached its final expiry.
                    if (!now.isBefore(foodExpiryDateTime)) {
                        return false;
                    }

                    // Hide donation after its pickup window ends.
                    return now.isBefore(pickupEndDateTime);
                })

                // Donation must have a valid pickup location.
                .filter(donation ->
                        donation.getPickupLatitude() != null
                        && donation.getPickupLongitude() != null
                        && donation.getPickupRadiusKm() != null
                )

                // Check receiver distance against selected radius.
                .filter(donation -> {

                    double distanceKm = calculateDistanceKm(
                            receiverLatitude,
                            receiverLongitude,
                            donation.getPickupLatitude(),
                            donation.getPickupLongitude()
                    );

                    return distanceKm <= donation.getPickupRadiusKm();
                })

                .map(this::toResponse)
                .toList();
    }

    // ---------------------------------------------------------
    // DONOR: MY DONATIONS
    // ---------------------------------------------------------

    public List<Map<String, Object>> getMyDonations() {

        Long donorId = currentUser.get().getId();

        return donationRepository
                .findByDonorIdOrderByCreatedAtDesc(donorId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ---------------------------------------------------------
    // DONOR: CREATE DONATION
    // ---------------------------------------------------------

    public Map<String, Object> addDonation(DonationInput input) {

        Donation donation = new Donation();

        copyDetails(input, donation);

        donation.setDonor(currentUser.get());
        donation.setExpired(false);
        donation.setAvailable(true);

        return toResponse(donationRepository.save(donation));
    }

    // ---------------------------------------------------------
    // DONOR: UPDATE DONATION
    // ---------------------------------------------------------

    public Map<String, Object> updateDonation(
            Long id,
            DonationInput input) {

        Donation donation = findDonation(id);

        checkOwner(donation);

        // Donation.createdAt is initialized with LocalDateTime.now() in
        // Donation.java, so use the same JVM-local basis for this 20-minute check.
        LocalDateTime now = LocalDateTime.now();

        if (donation.getCreatedAt() == null
                || !now.isBefore(donation.getCreatedAt().plusMinutes(20))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "The 20-minute editing period has expired."
            );
        }

        if (donation.isExpired()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This donation has expired and cannot be edited."
            );
        }

        copyDetails(input, donation);

        return toResponse(donationRepository.save(donation));
    }

    // ---------------------------------------------------------
    // DONOR: RESCHEDULE PICKUP
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> reschedulePickup(
            Long id,
            LocalDate pickupAvailableDate,
            LocalTime pickupStartTime,
            LocalTime pickupEndTime) {

        Donation donation = findDonation(id);

        checkOwner(donation);

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        if (donation.isExpired()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This donation has fully expired."
            );
        }

        if (donation.getExpiryDate() == null
                || donation.getPickupEndTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The existing donation pickup schedule is incomplete."
            );
        }

        // Food expiry is the midnight after expiryDate.
        LocalDateTime foodExpiryDateTime =
                donation.getExpiryDate()
                        .plusDays(1)
                        .atStartOfDay();

        if (!now.isBefore(foodExpiryDateTime)) {
            // The expiry scheduler persists the permanent expired state.
            // Do not save and then throw here: the transaction would roll back.
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This donation has fully expired."
            );
        }

        // A completed donation must never become available again.
        boolean alreadyCompleted =
                foodRequestRepository.existsByDonationIdAndStatusIn(
                        donation.getId(),
                        List.of(RequestStatus.COMPLETED)
                );

        if (alreadyCompleted) {
            // A completed donation must remain unavailable. Do not save and
            // then throw inside this transaction, because the exception can
            // roll the save back. A completed request is the permanent guard.
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "A completed donation cannot be rescheduled."
            );
        }

        // Existing pickup window ends on expiryDate + pickupEndTime.
        LocalDateTime existingPickupEndDateTime =
                donation.getExpiryDate()
                        .atTime(donation.getPickupEndTime());

        boolean pickupPeriodEnded =
                !now.isBefore(existingPickupEndDateTime);

        // A successful reschedule allows another edit for two minutes.
        LocalDateTime scheduleUpdatedAt =
                donation.getPickupScheduleUpdatedAt();

        boolean twoMinuteEditWindowActive =
                scheduleUpdatedAt != null
                && now.isBefore(scheduleUpdatedAt.plusMinutes(2));

        // Reschedule after pickup ends, or edit again within two minutes.
        if (!pickupPeriodEnded && !twoMinuteEditWindowActive) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Pickup time has not ended and the two-minute edit period has expired."
            );
        }

        if (pickupAvailableDate == null
                || pickupStartTime == null
                || pickupEndTime == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New pickup date, start time, and end time are required."
            );
        }

        // New pickup date must be valid.
        if (pickupAvailableDate.isBefore(LocalDate.now(BUSINESS_ZONE))
                || pickupAvailableDate.isAfter(donation.getExpiryDate())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New pickup date must be today or later and cannot be after the food expiry date."
            );
        }

        LocalDateTime newPickupStartDateTime =
                pickupAvailableDate.atTime(pickupStartTime);

        LocalDateTime newPickupEndDateTime =
                donation.getExpiryDate().atTime(pickupEndTime);

        // New pickup start must be in the future.
        if (!newPickupStartDateTime.isAfter(now)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New pickup start date and time must be in the future."
            );
        }

        // Pickup end must be later than pickup start.
        if (!newPickupEndDateTime.isAfter(newPickupStartDateTime)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup end date and time must be later than pickup start date and time."
            );
        }

        // -----------------------------------------------------
        // Expire old pending and approved requests.
        // They belong to the previous pickup schedule.
        // -----------------------------------------------------

        List<FoodRequest> oldRequests =
                foodRequestRepository.findByDonationIdAndStatusIn(
                        donation.getId(),
                        List.of(
                                RequestStatus.PENDING,
                                RequestStatus.APPROVED
                        )
                );

        for (FoodRequest request : oldRequests) {

            request.setStatus(RequestStatus.PICKUP_EXPIRED);

            // Invalidate any old pickup OTP.
            request.setPickupOtpHash(null);
            request.setPickupOtpEncrypted(null);
            request.setOtpExpiryTime(null);

            foodRequestRepository.save(request);
        }

        // -----------------------------------------------------
        // Save new pickup schedule.
        // -----------------------------------------------------

        donation.setPickupAvailableDate(pickupAvailableDate);
        donation.setPickupStartTime(pickupStartTime);
        donation.setPickupEndTime(pickupEndTime);

        // Start a fresh two-minute edit period.
        donation.setPickupScheduleUpdatedAt(now);

        // Donation becomes visible to eligible receivers again, including
        // receivers whose pickup start time is still in the future.
        donation.setAvailable(true);

        Donation savedDonation = donationRepository.save(donation);

        // Notify the donor only after the new schedule has been saved. The
        // notification service uses the schedule version for deduplication.
        notificationService.notifyPickupRescheduled(savedDonation);

        return toResponse(savedDonation);
    }

    // ---------------------------------------------------------
    // DONOR: REMOVE DONATION
    // ---------------------------------------------------------

    public void removeDonation(Long id) {

        Donation donation = findDonation(id);

        checkOwner(donation);

        donation.setAvailable(false);

        donationRepository.save(donation);
    }

    // ---------------------------------------------------------
    // FIND DONATION
    // ---------------------------------------------------------

    private Donation findDonation(Long id) {

        return donationRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Donation not found."
                        )
                );
    }

    // ---------------------------------------------------------
    // CHECK DONOR OWNERSHIP
    // ---------------------------------------------------------

    private void checkOwner(Donation donation) {

        if (donation.getDonor() == null
                || !donation.getDonor()
                        .getId()
                        .equals(currentUser.get().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot change this donation."
            );
        }
    }

    // ---------------------------------------------------------
    // COPY AND VALIDATE DONATION DETAILS
    // ---------------------------------------------------------

    private void copyDetails(
            DonationInput input,
            Donation donation) {

        if (input == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation details are required."
            );
        }

        if (input.pickupAvailableDate() == null
                || input.expiryDate() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Available pickup date and food expiry date are required."
            );
        }

        // Food expiry date cannot be before pickup available date.
        if (input.expiryDate()
                .isBefore(input.pickupAvailableDate())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expiry date must be the same as or later than the available pickup date."
            );
        }

        if (input.pickupStartTime() == null
                || input.pickupEndTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup start time and pickup end time are required."
            );
        }

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        LocalDateTime pickupStartDateTime =
                input.pickupAvailableDate()
                        .atTime(input.pickupStartTime());

        LocalDateTime pickupEndDateTime =
                input.expiryDate()
                        .atTime(input.pickupEndTime());

        // If pickup starts today, its start time must be in the future.
        if (input.pickupAvailableDate().equals(LocalDate.now(BUSINESS_ZONE))
                && !pickupStartDateTime.isAfter(now)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Today's pickup start time must be later than the current time."
            );
        }

        // Pickup start date cannot be in the past.
        if (input.pickupAvailableDate().isBefore(LocalDate.now(BUSINESS_ZONE))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup available date cannot be in the past."
            );
        }

        // Complete pickup end datetime must be after pickup start.
        if (!pickupEndDateTime.isAfter(pickupStartDateTime)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup end date and time must be later than pickup start date and time."
            );
        }

        if (input.pickupRadiusKm() == null
                || (input.pickupRadiusKm() != 10
                    && input.pickupRadiusKm() != 20
                    && input.pickupRadiusKm() != 30)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup radius must be 10, 20, or 30 km."
            );
        }

        donation.setTitle(input.title());
        donation.setDescription(input.description());
        donation.setCategory(input.category());
        donation.setQuantity(input.quantity());
        donation.setUnit(input.unit());

        donation.setExpiryDate(input.expiryDate());

        donation.setPickupAddress(input.pickupAddress());
        donation.setCity(input.city());
        donation.setImageUrl(input.imageUrl());

        donation.setPickupLatitude(input.pickupLatitude());
        donation.setPickupLongitude(input.pickupLongitude());
        donation.setPickupRadiusKm(input.pickupRadiusKm());

        donation.setPickupAvailableDate(
                input.pickupAvailableDate()
        );

        donation.setPickupStartTime(
                input.pickupStartTime()
        );

        donation.setPickupEndTime(
                input.pickupEndTime()
        );

        // Preserve the existing availability state on ordinary edits.
        // New donations and successful reschedules enable availability explicitly.
    }

    // ---------------------------------------------------------
    // DONATION RESPONSE
    // ---------------------------------------------------------

    private Map<String, Object> toResponse(Donation donation) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", donation.getId());
        response.put("title", donation.getTitle());

        response.put(
                "description",
                donation.getDescription() == null
                        ? ""
                        : donation.getDescription()
        );

        response.put("category", donation.getCategory());
        response.put("quantity", donation.getQuantity());
        response.put("unit", donation.getUnit());

        response.put("expiryDate", donation.getExpiryDate());

        response.put("pickupAddress", donation.getPickupAddress());
        response.put("city", donation.getCity());

        response.put(
                "imageUrl",
                donation.getImageUrl() == null
                        ? ""
                        : donation.getImageUrl()
        );

        response.put("pickupLatitude", donation.getPickupLatitude());
        response.put("pickupLongitude", donation.getPickupLongitude());
        response.put("pickupRadiusKm", donation.getPickupRadiusKm());

        response.put(
                "pickupAvailableDate",
                donation.getPickupAvailableDate()
        );

        response.put("pickupStartTime", donation.getPickupStartTime());
        response.put("pickupEndTime", donation.getPickupEndTime());

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);

        LocalDateTime pickupEndDateTime = null;
        LocalDateTime foodExpiryDateTime = null;

        if (donation.getExpiryDate() != null) {

            foodExpiryDateTime =
                    donation.getExpiryDate()
                            .plusDays(1)
                            .atStartOfDay();

            if (donation.getPickupEndTime() != null) {
                pickupEndDateTime =
                        donation.getExpiryDate()
                                .atTime(donation.getPickupEndTime());
            }
        }

        boolean pickupTimeEnded =
                pickupEndDateTime != null
                && !now.isBefore(pickupEndDateTime);

        boolean foodExpired =
                donation.isExpired()
                || (foodExpiryDateTime != null
                    && !now.isBefore(foodExpiryDateTime));

        LocalDateTime scheduleUpdatedAt =
                donation.getPickupScheduleUpdatedAt();

        boolean scheduleEditWindowActive =
                scheduleUpdatedAt != null
                && now.isBefore(scheduleUpdatedAt.plusMinutes(2));

        // Reschedule is available after pickup ends.
        // After a reschedule, it remains available during the
        // two-minute edit period.
        boolean canReschedulePickup =
                !foodExpired
                && (pickupTimeEnded || scheduleEditWindowActive);

        boolean editPeriodEnded =
                scheduleUpdatedAt != null
                && !scheduleEditWindowActive
                && !pickupTimeEnded
                && !foodExpired;

        boolean pickupNotStarted =
                donation.getPickupAvailableDate() != null
                && donation.getPickupStartTime() != null
                && now.isBefore(donation.getPickupAvailableDate()
                        .atTime(donation.getPickupStartTime()));

        response.put("pickupNotStarted", pickupNotStarted);
        response.put("pickupTimeEnded", pickupTimeEnded);
        response.put(
                "scheduleEditWindowActive",
                scheduleEditWindowActive
        );
        response.put("canReschedulePickup", canReschedulePickup);
        response.put("editPeriodEnded", editPeriodEnded);

        response.put(
                "pickupScheduleUpdatedAt",
                scheduleUpdatedAt
        );

        response.put("expired", foodExpired);

        response.put(
                "donorName",
                donation.getDonor() == null
                        ? ""
                        : donation.getDonor().getFullName()
        );

        response.put("available", donation.isAvailable() && !foodExpired && !pickupTimeEnded);

        if (donation.getCreatedAt() != null) {
            response.put(
                    "createdAtEpoch",
                    donation.getCreatedAt()
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
            );
        }

        return response;
    }

    // ---------------------------------------------------------
    // DONATION INPUT
    // ---------------------------------------------------------

    public record DonationInput(
            String title,
            String description,
            String category,
            Double quantity,
            String unit,
            LocalDate expiryDate,
            String pickupAddress,
            String city,
            String imageUrl,
            Double pickupLatitude,
            Double pickupLongitude,
            Integer pickupRadiusKm,
            LocalDate pickupAvailableDate,
            LocalTime pickupStartTime,
            LocalTime pickupEndTime
    ) {
    }

    // ---------------------------------------------------------
    // DISTANCE CALCULATION
    // ---------------------------------------------------------

    private double calculateDistanceKm(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2) {

        final int EARTH_RADIUS_KM = 6371;

        double latDistance =
                Math.toRadians(latitude2 - latitude1);

        double lonDistance =
                Math.toRadians(longitude2 - longitude1);

        double a =
                Math.sin(latDistance / 2)
                * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(latitude1))
                * Math.cos(Math.toRadians(latitude2))
                * Math.sin(lonDistance / 2)
                * Math.sin(lonDistance / 2);

        double c =
                2 * Math.atan2(
                        Math.sqrt(a),
                        Math.sqrt(1 - a)
                );

        return EARTH_RADIUS_KM * c;
    }
}
