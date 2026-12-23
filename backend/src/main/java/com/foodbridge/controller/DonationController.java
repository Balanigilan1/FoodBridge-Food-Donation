package com.foodbridge.controller;

import com.foodbridge.service.DonationService;
import com.foodbridge.service.DonationService.DonationInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;

@RestController
@RequestMapping("/api/donations")
public class DonationController {

    private final DonationService donationService;

    public DonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    /**
     * Request body used when a donor creates or updates a donation.
     *
     * Date/time relationship checks are also enforced by DonationService,
     * where the complete pickup start and end date-times can be compared.
     */
    public record DonationForm(
            @NotBlank String title,
            String description,
            @NotBlank String category,
            @NotNull @Positive Double quantity,
            @NotBlank String unit,
            @NotNull @FutureOrPresent LocalDate expiryDate,
            @NotBlank String pickupAddress,
            @NotBlank String city,
            String imageUrl,
            Double pickupLatitude,
            Double pickupLongitude,
            @NotNull @Min(10) @Max(30) Integer pickupRadiusKm,
            @NotNull LocalDate pickupAvailableDate,
            @NotNull LocalTime pickupStartTime,
            @NotNull LocalTime pickupEndTime
    ) {
        public DonationInput toInput() {
            return new DonationInput(
                    title,
                    description,
                    category,
                    quantity,
                    unit,
                    expiryDate,
                    pickupAddress,
                    city,
                    imageUrl,
                    pickupLatitude,
                    pickupLongitude,
                    pickupRadiusKm,
                    pickupAvailableDate,
                    pickupStartTime,
                    pickupEndTime
            );
        }
    }

    /**
     * Request body used when a donor reschedules the pickup window.
     * The food expiry date is unchanged during rescheduling.
     */
    public record PickupRescheduleForm(
            @NotNull LocalDate pickupAvailableDate,
            @NotNull LocalTime pickupStartTime,
            @NotNull LocalTime pickupEndTime
    ) {
    }

    /**
     * Receiver browser.
     *
     * The controller deliberately does not check whether pickup has started.
     * DonationService applies the visibility rules: a published donation can
     * be returned before its future pickup start, and remains eligible until
     * its pickup end date-time, subject to expiry and radius checks.
     */
    @GetMapping
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> getDonations(
            @RequestParam(required = false) String city,
            @RequestParam Double receiverLatitude,
            @RequestParam Double receiverLongitude) {

        return ResponseEntity.ok(
                donationService.getAvailableDonations(
                        city,
                        receiverLatitude,
                        receiverLongitude
                )
        );
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> getMyDonations() {
        return ResponseEntity.ok(donationService.getMyDonations());
    }

    @PostMapping
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> addDonation(
            @Valid @RequestBody DonationForm form) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(donationService.addDonation(form.toInput()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> updateDonation(
            @PathVariable Long id,
            @Valid @RequestBody DonationForm form) {

        return ResponseEntity.ok(
                donationService.updateDonation(id, form.toInput())
        );
    }

    @PutMapping("/{id}/reschedule-pickup")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> reschedulePickup(
            @PathVariable Long id,
            @Valid @RequestBody PickupRescheduleForm form) {

        return ResponseEntity.ok(
                donationService.reschedulePickup(
                        id,
                        form.pickupAvailableDate(),
                        form.pickupStartTime(),
                        form.pickupEndTime()
                )
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<Void> deleteDonation(@PathVariable Long id) {
        donationService.removeDonation(id);
        return ResponseEntity.noContent().build();
    }
}
