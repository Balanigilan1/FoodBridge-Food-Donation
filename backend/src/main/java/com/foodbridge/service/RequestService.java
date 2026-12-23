package com.foodbridge.service;

import com.foodbridge.model.Donation;
import com.foodbridge.model.FoodRequest;
import com.foodbridge.model.RequestStatus;
import com.foodbridge.model.User;
import com.foodbridge.repo.DonationRepository;
import com.foodbridge.repo.FoodRequestRepository;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RequestService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final int OTP_VALIDITY_MINUTES = 10;

    private final FoodRequestRepository requestRepository;
    private final DonationRepository donationRepository;
    private final CurrentUser currentUser;
    private final PasswordEncoder passwordEncoder;
    private final PickupOtpEncryption pickupOtpEncryption;
    private final NotificationService notificationService;
    private final SecureRandom secureRandom = new SecureRandom();

    public RequestService(
            FoodRequestRepository requestRepository,
            DonationRepository donationRepository,
            CurrentUser currentUser,
            PasswordEncoder passwordEncoder,
            PickupOtpEncryption pickupOtpEncryption,
            NotificationService notificationService) {

        this.requestRepository = requestRepository;
        this.donationRepository = donationRepository;
        this.currentUser = currentUser;
        this.passwordEncoder = passwordEncoder;
        this.pickupOtpEncryption = pickupOtpEncryption;
        this.notificationService = notificationService;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE);
    }

    // ---------------------------------------------------------
    // AUTOMATICALLY EXPIRE REQUESTS WHEN THE PICKUP WINDOW ENDS
    // ---------------------------------------------------------

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void expirePickupRequests() {

        LocalDateTime currentTime = now();

        List<FoodRequest> activeRequests =
                requestRepository.findByStatusIn(
                        List.of(RequestStatus.PENDING, RequestStatus.APPROVED)
                );

        for (FoodRequest request : activeRequests) {

            Donation donation = request.getDonation();

            if (donation == null
                    || donation.getPickupEndDateTime() == null) {
                continue;
            }

            // A request expires when the donor's pickup window ends.
            // The pickup start time does not control when a donation
            // first appears in the receiver's Browser tab.
            if (!currentTime.isBefore(donation.getPickupEndDateTime())) {

                request.setStatus(RequestStatus.PICKUP_EXPIRED);
                clearOtp(request);
                requestRepository.save(request);

                // Keep it unavailable until the donor reschedules it.
                donation.setAvailable(false);
                donationRepository.save(donation);

                // Do not send a rescheduling alert after permanent food expiry.
                // Permanent-expiry notifications are handled by File 10.
                if (!donation.isExpiredAt(currentTime)) {
                    // Event-key deduplication ensures multiple requests for
                    // this donation create one donor alert for this schedule.
                    notificationService.notifyPickupWindowEnded(donation);
                }
            }
        }

        // Also notify donors whose pickup window ended without any request.
        // The repository query returns only currently available, non-expired
        // donations whose food expiry date is today or later. Marking them
        // unavailable prevents repeated scanning on subsequent scheduler runs.
        List<Donation> donationsWithoutActiveRequests =
                donationRepository
                        .findByAvailableTrueAndExpiredFalseAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(
                                currentTime.toLocalDate()
                        );

        for (Donation donation : donationsWithoutActiveRequests) {
            LocalDateTime pickupEnd = donation.getPickupEndDateTime();

            if (pickupEnd == null || currentTime.isBefore(pickupEnd)
                    || donation.isExpiredAt(currentTime)) {
                continue;
            }

            donation.setAvailable(false);
            donationRepository.save(donation);

            notificationService.notifyPickupWindowEnded(donation);
        }
    }

    // ---------------------------------------------------------
    // RECEIVER: REQUEST FOOD
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> requestFood(
            Long donationId,
            String message,
            Double receiverLatitude,
            Double receiverLongitude) {

        Donation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Donation not found"
                ));

        LocalDateTime currentTime = now();

        if (!donation.isAvailable()
                || donation.isExpiredAt(currentTime)
                || donation.getPickupAvailableDate() == null
                || donation.getPickupStartTime() == null
                || donation.getExpiryDate() == null
                || donation.getPickupEndTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation is unavailable"
            );
        }

        LocalDateTime pickupStartDateTime =
                donation.getPickupStartDateTime();

        LocalDateTime pickupEndDateTime =
                donation.getPickupEndDateTime();

        if (pickupStartDateTime == null
                || pickupEndDateTime == null
                || !pickupEndDateTime.isAfter(pickupStartDateTime)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation pickup period is invalid"
            );
        }

        // Important: do not reject a request just because the pickup
        // start date/time is in the future. Published donations must
        // be visible and requestable before pickup begins.
        if (!currentTime.isBefore(pickupEndDateTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup time has ended"
            );
        }

        if (receiverLatitude == null || receiverLongitude == null
                || receiverLatitude < -90 || receiverLatitude > 90
                || receiverLongitude < -180 || receiverLongitude > 180) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid receiver location is required"
            );
        }

        if (donation.getPickupLatitude() == null
                || donation.getPickupLongitude() == null
                || donation.getPickupRadiusKm() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation location or pickup radius is not configured"
            );
        }

        double distanceKm = calculateDistanceKm(
                receiverLatitude,
                receiverLongitude,
                donation.getPickupLatitude(),
                donation.getPickupLongitude()
        );

        if (distanceKm > donation.getPickupRadiusKm()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are outside the allowed pickup distance for this donation"
            );
        }

        User receiver = currentUser.get();

        if (donation.getDonor() == null
                || donation.getDonor().getId().equals(receiver.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot request your own donation"
            );
        }

        if (requestRepository.existsByDonationIdAndReceiverIdAndStatusIn(
                donationId,
                receiver.getId(),
                List.of(RequestStatus.PENDING, RequestStatus.APPROVED))) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have an active request"
            );
        }

        FoodRequest request = new FoodRequest();
        request.setDonation(donation);
        request.setReceiver(receiver);
        request.setMessage(message == null ? "" : message.trim());

        FoodRequest savedRequest = requestRepository.save(request);
        notificationService.notifyRequestReceived(savedRequest);
        return toResponse(savedRequest);
    }

    // ---------------------------------------------------------
    // RECEIVER: MY REQUESTS
    // ---------------------------------------------------------

    public List<Map<String, Object>> getMyRequests() {

        return requestRepository
                .findByReceiverIdOrderByCreatedAtDesc(currentUser.get().getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ---------------------------------------------------------
    // DONOR: INCOMING REQUESTS FOR MY DONATIONS
    // ---------------------------------------------------------

    public List<Map<String, Object>> getRequestsForMyDonations() {

        return requestRepository
                .findByDonationDonorIdOrderByCreatedAtDesc(currentUser.get().getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ---------------------------------------------------------
    // RECEIVER: CONFIRM PICKUP SCHEDULE
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> schedulePickup(
            Long requestId,
            LocalDate pickupScheduledDate,
            LocalTime pickupScheduledTime) {

        FoodRequest request = requestRepository
                .findByIdAndReceiverId(requestId, currentUser.get().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found"
                ));

        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup can only be scheduled after donor approval"
            );
        }

        if (request.getPickupScheduleConfirmedAt() != null
                || request.getPickupScheduledDate() != null
                || request.getPickupScheduledTime() != null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Pickup schedule has already been confirmed"
            );
        }

        Donation donation = request.getDonation();
        LocalDateTime currentTime = now();

        if (donation.isExpiredAt(currentTime)
                || donation.getPickupStartDateTime() == null
                || donation.getPickupEndDateTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation pickup availability is no longer valid"
            );
        }

        if (!currentTime.isBefore(donation.getPickupEndDateTime())) {
            expireRequestNow(request, donation);
            return toResponse(request);
        }

        if (pickupScheduledDate == null || pickupScheduledTime == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pickup date and time are required"
            );
        }

        LocalDateTime pickupStartDateTime =
                donation.getPickupStartDateTime();

        LocalDateTime pickupEndDateTime =
                donation.getPickupEndDateTime();

        LocalDateTime selectedPickupDateTime =
                pickupScheduledDate.atTime(pickupScheduledTime);

        if (!pickupEndDateTime.isAfter(pickupStartDateTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donor pickup period is invalid"
            );
        }

        if (selectedPickupDateTime.isBefore(pickupStartDateTime)
                || !selectedPickupDateTime.isBefore(pickupEndDateTime)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selected pickup date and time are outside the donor's pickup availability"
            );
        }

        if (!selectedPickupDateTime.isAfter(currentTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select a future pickup date and time"
            );
        }


request.setPickupScheduledDate(pickupScheduledDate);
request.setPickupScheduledTime(pickupScheduledTime);
request.setPickupScheduleConfirmedAt(currentTime);

// Save the receiver's confirmed pickup schedule.
FoodRequest savedRequest = requestRepository.save(request);

// ---------------------------------------------------------
// AUTOMATICALLY REJECT ALL OTHER ACTIVE REQUESTS
// FOR THE SAME DONATION
// ---------------------------------------------------------

List<FoodRequest> otherActiveRequests =
        requestRepository.findByDonationIdAndStatusIn(
                donation.getId(),
                List.of(
                        RequestStatus.PENDING,
                        RequestStatus.APPROVED
                )
        );

for (FoodRequest otherRequest : otherActiveRequests) {

    // Never reject the receiver who just confirmed the schedule.
    if (otherRequest.getId().equals(savedRequest.getId())) {
        continue;
    }

    // Reject all other pending or approved requests.
    otherRequest.setStatus(RequestStatus.REJECTED);

    // Remove any previously generated OTP, if present.
    clearOtp(otherRequest);

    FoodRequest rejectedRequest =
            requestRepository.save(otherRequest);

    // Notify the other receiver about the rejection.
    notificationService.notifyRequestRejected(rejectedRequest);
}

// Notify the selected receiver's schedule confirmation.
notificationService.notifyPickupScheduleConfirmed(savedRequest);

return toResponse(savedRequest);

    }

    // ---------------------------------------------------------
    // DONOR: GENERATE PICKUP OTP
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> generatePickupOtp(Long requestId) {

        FoodRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found"
                ));

        Donation donation = request.getDonation();

        if (donation.getDonor() == null
                || !donation.getDonor().getId().equals(currentUser.get().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot generate OTP for this request"
            );
        }

        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OTP can only be generated for approved requests"
            );
        }

        if (request.getPickupScheduleConfirmedAt() == null
                || request.getPickupScheduledDate() == null
                || request.getPickupScheduledTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receiver must confirm the pickup schedule before OTP generation"
            );
        }

        LocalDateTime currentTime = now();

        if (donation.isExpiredAt(currentTime)
                || donation.getPickupEndDateTime() == null
                || !currentTime.isBefore(donation.getPickupEndDateTime())) {

            expireRequestNow(request, donation);
            return Map.of(
                    "requestId", request.getId(),
                    "status", request.getStatus(),
                    "message", "Pickup window has ended. The request has expired."
            );
        }

        String otp = String.valueOf(
                secureRandom.nextInt(100000, 1000000)
        );

        request.setPickupOtpHash(passwordEncoder.encode(otp));
        request.setPickupOtpEncrypted(pickupOtpEncryption.encrypt(otp));

        LocalDateTime expiryTime =
                currentTime.plusMinutes(OTP_VALIDITY_MINUTES);

        request.setOtpExpiryTime(expiryTime);
        request.setOtpVerified(false);
        request.setOtpAttempts(0);

        FoodRequest savedRequest = requestRepository.save(request);
        notificationService.notifyPickupOtpGenerated(savedRequest);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("requestId", request.getId());
        response.put("pickupOtp", otp);
        response.put("expiresAt", expiryTime);

        return response;
    }

    // ---------------------------------------------------------
    // RECEIVER: VIEW GENERATED PICKUP OTP
    // ---------------------------------------------------------

    @Transactional
public Map<String, Object> getPickupOtpForReceiver(Long requestId) {

    FoodRequest request = requestRepository
            .findByIdAndReceiverId(requestId, currentUser.get().getId())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Request not found"
            ));

    if (request.getStatus() != RequestStatus.APPROVED
            || request.getPickupScheduleConfirmedAt() == null) {

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "This request is not awaiting pickup verification"
        );
    }

    if (request.getPickupOtpEncrypted() == null
            || request.getOtpExpiryTime() == null) {

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The donor has not generated an active pickup OTP yet"
        );
    }

    LocalDateTime currentTime = now();

    if (!currentTime.isBefore(request.getOtpExpiryTime())) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "OTP has expired. Ask the donor to generate a new one"
        );
    }

    Donation donation = request.getDonation();

    if (donation.isExpiredAt(currentTime)
            || donation.getPickupEndDateTime() == null
            || !currentTime.isBefore(donation.getPickupEndDateTime())) {

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The pickup window has ended"
        );
    }
    notificationService.notifyPickupOtpRequested(request);

    // Never reveal or decrypt the OTP for the receiver.
    // The receiver must obtain it verbally from the donor.

    Map<String, Object> response = new LinkedHashMap<>();
    response.put("requestId", request.getId());
    response.put("otpAvailable", true);
    response.put("expiresAt", request.getOtpExpiryTime());
    response.put("message", "Ask the donor for the OTP and enter it manually.");

    return response;
}


    // ---------------------------------------------------------
    // RECEIVER: VERIFY PICKUP OTP AND COMPLETE DONATION
    // ---------------------------------------------------------

    public Map<String, Object> verifyPickupOtp(
            Long requestId,
            String enteredOtp) {

        FoodRequest request = requestRepository
                .findByIdAndReceiverId(requestId, currentUser.get().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found"
                ));

        if (request.getStatus() != RequestStatus.APPROVED
                || request.getPickupScheduleConfirmedAt() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This request is not awaiting pickup verification"
            );
        }

        if (request.isOtpVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This OTP has already been used"
            );
        }

        if (request.getPickupOtpHash() == null
                || request.getOtpExpiryTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active OTP. Please ask the donor to generate one"
            );
        }

        LocalDateTime currentTime = now();
        Donation donation = request.getDonation();

        if (donation.isExpiredAt(currentTime)
                || donation.getPickupEndDateTime() == null
                || !currentTime.isBefore(donation.getPickupEndDateTime())) {

            expireRequestNow(request, donation);
            return toResponse(request);
        }

        if (!currentTime.isBefore(request.getOtpExpiryTime())) {
            clearOtp(request);
            requestRepository.save(request);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OTP has expired. Please ask the donor to generate a new OTP"
            );
        }

        if (request.getOtpAttempts() >= MAX_OTP_ATTEMPTS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Maximum OTP attempts reached. Please ask the donor to generate a new OTP"
            );
        }

        if (enteredOtp == null
                || !passwordEncoder.matches(
                        enteredOtp,
                        request.getPickupOtpHash()
                )) {

            request.setOtpAttempts(request.getOtpAttempts() + 1);

            if (request.getOtpAttempts() >= MAX_OTP_ATTEMPTS) {
                clearOtp(request);
            }

            requestRepository.save(request);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    request.getOtpAttempts() >= MAX_OTP_ATTEMPTS
                            ? "Maximum OTP attempts reached. Ask the donor to generate a new OTP"
                            : "Incorrect OTP. Please try again"
            );
        }

        request.setOtpVerified(true);
        request.setStatus(RequestStatus.COMPLETED);
        clearOtp(request);

        // Completed donations must never become available again.
        donation.setAvailable(false);
        donationRepository.save(donation);

        FoodRequest savedRequest = requestRepository.save(request);
        notificationService.notifyDonationCompleted(savedRequest);
        return toResponse(savedRequest);
    }

    // ---------------------------------------------------------
    // DONOR: APPROVE OR REJECT AN INCOMING REQUEST
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> changeStatus(Long requestId, String status) {

        FoodRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found"
                ));

        Donation donation = request.getDonation();

        if (donation.getDonor() == null
                || !donation.getDonor().getId().equals(currentUser.get().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot update this request"
            );
        }

        if (request.getStatus() != RequestStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This request has already been processed"
            );
        }

        if (status == null
                || (!status.equalsIgnoreCase("APPROVED")
                        && !status.equalsIgnoreCase("REJECTED"))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid request status"
            );
        }

        RequestStatus newStatus =
                RequestStatus.valueOf(status.toUpperCase());

        LocalDateTime currentTime = now();

        // A request cannot be rejected or approved after its pickup window
        // has ended, or after the food has permanently expired.
        if (donation.isExpiredAt(currentTime)
                || donation.getPickupEndDateTime() == null
                || !currentTime.isBefore(donation.getPickupEndDateTime())) {
            expireRequestNow(request, donation);
            return toResponse(request);
        }

        if (newStatus == RequestStatus.REJECTED) {
            request.setStatus(RequestStatus.REJECTED);
            FoodRequest savedRequest = requestRepository.save(request);
            notificationService.notifyRequestRejected(savedRequest);
            return toResponse(savedRequest);
        }

        if (!donation.isAvailable()
                || donation.isExpiredAt(currentTime)
                || donation.getPickupStartDateTime() == null
                || donation.getPickupEndDateTime() == null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This donation is no longer available"
            );
        }

        if (!donation.getPickupEndDateTime()
                .isAfter(donation.getPickupStartDateTime())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Donation pickup period is invalid"
            );
        }

        // Approval is allowed before pickup starts. It is only blocked
        // once the pickup end datetime has passed.
        if (!currentTime.isBefore(donation.getPickupEndDateTime())) {
            expireRequestNow(request, donation);
            return toResponse(request);
        }

        request.setStatus(RequestStatus.APPROVED);

        // Hide the donation from every receiver immediately after approval.
        donation.setAvailable(false);
        donationRepository.save(donation);

        FoodRequest savedRequest = requestRepository.save(request);
        notificationService.notifyRequestApproved(savedRequest);
        return toResponse(savedRequest);
    }

    // ---------------------------------------------------------
    // RECEIVER: CANCEL REQUEST BEFORE CONFIRMING PICKUP SCHEDULE
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> cancelRequest(Long requestId) {

        FoodRequest request = requestRepository
                .findByIdAndReceiverId(requestId, currentUser.get().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found"
                ));

        if (request.getStatus() != RequestStatus.PENDING
                && request.getStatus() != RequestStatus.APPROVED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This request cannot be cancelled"
            );
        }

        // Once the receiver confirms the pickup schedule, cancellation
        // is disabled even if the donor has not generated an OTP yet.
        if (request.getPickupScheduleConfirmedAt() != null
                || request.getPickupScheduledDate() != null
                || request.getPickupScheduledTime() != null
                || request.getPickupOtpHash() != null
                || request.getPickupOtpEncrypted() != null
                || request.isOtpVerified()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This request cannot be cancelled after pickup schedule confirmation"
            );
        }

        Donation donation = request.getDonation();
        LocalDateTime currentTime = now();

        if (donation.isExpiredAt(currentTime)
                || donation.getPickupEndDateTime() == null
                || !currentTime.isBefore(donation.getPickupEndDateTime())) {

            expireRequestNow(request, donation);
            return toResponse(request);
        }

        boolean wasApproved =
                request.getStatus() == RequestStatus.APPROVED;

        request.setStatus(RequestStatus.CANCELLED);
        FoodRequest savedRequest = requestRepository.save(request);

        if (wasApproved) {

            boolean anotherApprovedRequestExists =
                    requestRepository.existsByDonationIdAndStatusIn(
                            donation.getId(),
                            List.of(RequestStatus.APPROVED)
                    );

            boolean completedRequestExists =
                    requestRepository.existsByDonationIdAndStatusIn(
                            donation.getId(),
                            List.of(RequestStatus.COMPLETED)
                    );

            // Reopen only if no other approved request owns the donation
            // and the donation has never been completed.
            if (!anotherApprovedRequestExists
                    && !completedRequestExists
                    && !donation.isExpiredAt(currentTime)
                    && currentTime.isBefore(donation.getPickupEndDateTime())) {

                donation.setAvailable(true);
                donationRepository.save(donation);
            }
        }

        notificationService.notifyRequestCancelled(savedRequest);
        return toResponse(savedRequest);
    }

    // ---------------------------------------------------------
    // RESPONSE MAPPING
    // ---------------------------------------------------------

    private Map<String, Object> toResponse(FoodRequest request) {

        Map<String, Object> response = new LinkedHashMap<>();

        Donation donation = request.getDonation();
        LocalDateTime currentTime = now();

        response.put("id", request.getId());

        response.put("donationId", donation.getId());
        response.put("donationTitle", donation.getTitle());
        response.put("quantity", donation.getQuantity());
        response.put("unit", donation.getUnit());

        response.put("receiverName", request.getReceiver().getFullName());
        response.put("receiverEmail", request.getReceiver().getEmail());

        response.put("status", request.getStatus());
        response.put("message", request.getMessage() == null ? "" : request.getMessage());
        response.put("createdAt", request.getCreatedAt());

        response.put("pickupAvailableDate", donation.getPickupAvailableDate());
        response.put("pickupStartTime", donation.getPickupStartTime());
        response.put("pickupEndTime", donation.getPickupEndTime());
        response.put("expiryDate", donation.getExpiryDate());

        response.put("pickupScheduledDate", request.getPickupScheduledDate());
        response.put("pickupScheduledTime", request.getPickupScheduledTime());
        response.put("pickupScheduleConfirmedAt", request.getPickupScheduleConfirmedAt());
     // ---------------------------------------------------------
     // RECEIVER-ONLY PICKUP DIRECTIONS
     // Reveal the donor's pickup location only after this
     // receiver has confirmed the pickup schedule.
     // ---------------------------------------------------------

     User loggedInUser = currentUser.get();

     boolean isAuthorizedReceiver =
             request.getReceiver() != null
             && request.getReceiver().getId().equals(loggedInUser.getId());

     boolean canAccessPickupDirections =
             isAuthorizedReceiver
             && request.getStatus() == RequestStatus.APPROVED
             && request.getPickupScheduleConfirmedAt() != null
             && request.getPickupScheduledDate() != null
             && request.getPickupScheduledTime() != null;

     response.put("canGetDirections", canAccessPickupDirections);

     if (canAccessPickupDirections) {
         response.put("pickupAddress", donation.getPickupAddress());
         response.put("pickupCity", donation.getCity());
         response.put("pickupLatitude", donation.getPickupLatitude());
         response.put("pickupLongitude", donation.getPickupLongitude());
     }

        boolean pickupConfirmed =
                request.getPickupScheduleConfirmedAt() != null;

        boolean requestActive =
                request.getStatus() == RequestStatus.PENDING
                || request.getStatus() == RequestStatus.APPROVED;

        boolean pickupWindowNotEnded =
                donation.getPickupEndDateTime() != null
                && currentTime.isBefore(donation.getPickupEndDateTime())
                && !donation.isExpiredAt(currentTime);

        response.put("pickupScheduleConfirmed", pickupConfirmed);
        response.put("canCancel",
                requestActive && !pickupConfirmed && pickupWindowNotEnded);

        response.put("canApprove",
                request.getStatus() == RequestStatus.PENDING
                && donation.isAvailable()
                && pickupWindowNotEnded);

        response.put("canReject",
                request.getStatus() == RequestStatus.PENDING
                && pickupWindowNotEnded);

        response.put("canConfirmPickupSchedule",
                request.getStatus() == RequestStatus.APPROVED
                && !pickupConfirmed
                && pickupWindowNotEnded);

        response.put("canGeneratePickupOtp",
                request.getStatus() == RequestStatus.APPROVED
                && pickupConfirmed
                && pickupWindowNotEnded);

        response.put("otpGenerated",
                request.getPickupOtpEncrypted() != null
                && request.getOtpExpiryTime() != null
                && currentTime.isBefore(request.getOtpExpiryTime()));

        return response;
    }

    // ---------------------------------------------------------
    // SHARED REQUEST / OTP HELPERS
    // ---------------------------------------------------------

    private void expireRequestNow(
            FoodRequest request,
            Donation donation) {

        if (request.getStatus() == RequestStatus.PENDING
                || request.getStatus() == RequestStatus.APPROVED) {

            request.setStatus(RequestStatus.PICKUP_EXPIRED);
            clearOtp(request);
            requestRepository.save(request);
        }

        donation.setAvailable(false);
        donationRepository.save(donation);

        LocalDateTime currentTime = now();
        LocalDateTime pickupEndDateTime = donation.getPickupEndDateTime();
        if (!donation.isExpiredAt(currentTime)
                && pickupEndDateTime != null
                && !currentTime.isBefore(pickupEndDateTime)) {
            notificationService.notifyPickupWindowEnded(donation);
        }
    }

    private void clearOtp(FoodRequest request) {
        request.setPickupOtpHash(null);
        request.setPickupOtpEncrypted(null);
        request.setOtpExpiryTime(null);
    }

    private double calculateDistanceKm(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2) {

        final int earthRadiusKm = 6371;

        double latDistance = Math.toRadians(latitude2 - latitude1);
        double lonDistance = Math.toRadians(longitude2 - longitude1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(latitude1))
                * Math.cos(Math.toRadians(latitude2))
                * Math.sin(lonDistance / 2)
                * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return earthRadiusKm * c;
    }
}
