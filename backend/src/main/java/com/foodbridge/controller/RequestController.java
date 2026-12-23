package com.foodbridge.controller;

import com.foodbridge.service.RequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;

@RestController
@RequestMapping("/api")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    // Receiver's optional message and current location for radius validation.
    public record RequestMessage(
            String message,
            Double receiverLatitude,
            Double receiverLongitude
    ) {
    }

    // Donor's approval or rejection decision.
    public record StatusUpdate(String status) {
    }

    // Receiver's selected pickup appointment.
    public record PickupSchedule(
            LocalDate pickupScheduledDate,
            LocalTime pickupScheduledTime
    ) {
    }

    // OTP entered by the receiver at pickup.
    public record OtpVerification(String otp) {
    }

    /**
     * Receiver submits a request for a donation.
     *
     * A future pickup start does not prevent requesting. RequestService
     * validates radius, publication availability, expiry, and pickup end.
     */
    @PostMapping("/donations/{id}/requests")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> requestFood(
            @PathVariable Long id,
            @RequestBody(required = false) RequestMessage body) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.requestFood(
                        id,
                        body == null ? "" : body.message(),
                        body == null ? null : body.receiverLatitude(),
                        body == null ? null : body.receiverLongitude()
                ));
    }

    // Receiver: list their own requests.
    @GetMapping("/requests/mine")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> getMyRequests() {
        return ResponseEntity.ok(requestService.getMyRequests());
    }

    // Donor: list requests received for the donor's donations.
    @GetMapping("/requests/for-my-donations")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> getIncomingRequests() {
        return ResponseEntity.ok(requestService.getRequestsForMyDonations());
    }

    // Donor: approve or reject a pending request.
    @PatchMapping("/requests/{id}/status")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> updateRequestStatus(
            @PathVariable Long id,
            @RequestBody(required = false) StatusUpdate body) {

        return ResponseEntity.ok(
                requestService.changeStatus(
                        id,
                        body == null ? "" : body.status()
                )
        );
    }

    // Receiver: confirm a pickup date and time after donor approval.
    @PostMapping("/requests/{id}/schedule")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> schedulePickup(
            @PathVariable Long id,
            @RequestBody(required = false) PickupSchedule body) {

        return ResponseEntity.ok(
                requestService.schedulePickup(
                        id,
                        body == null ? null : body.pickupScheduledDate(),
                        body == null ? null : body.pickupScheduledTime()
                )
        );
    }

    // Donor: generate the pickup OTP after receiver schedule confirmation.
    @PostMapping("/requests/{id}/generate-otp")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> generatePickupOtp(@PathVariable Long id) {
        return ResponseEntity.ok(requestService.generatePickupOtp(id));
    }

    // Receiver: retrieve the generated OTP when permitted by the service.
    @GetMapping("/requests/{id}/pickup-otp")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> getPickupOtpForReceiver(@PathVariable Long id) {
        return ResponseEntity.ok(
                requestService.getPickupOtpForReceiver(id)
        );
    }

    // Receiver: submit the OTP to complete the donation.
    @PostMapping("/requests/{id}/verify-otp")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> verifyPickupOtp(
            @PathVariable Long id,
            @RequestBody(required = false) OtpVerification body) {

        return ResponseEntity.ok(
                requestService.verifyPickupOtp(
                        id,
                        body == null ? null : body.otp()
                )
        );
    }

    // Receiver: cancel before confirming the pickup schedule.
    @DeleteMapping("/requests/{id}")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> cancelRequest(@PathVariable Long id) {
        return ResponseEntity.ok(requestService.cancelRequest(id));
    }
}
