package com.foodbridge.controller;

import com.foodbridge.service.DonationService;  
import com.foodbridge.service.DonationService.DonationInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/donations")
public class DonationController {
    private final DonationService donationService;

    public DonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    public record DonationForm(@NotBlank String title, String description, @NotBlank String category,
                               @Positive Double quantity, @NotBlank String unit,
                               @FutureOrPresent LocalDate expiryDate, @NotBlank String pickupAddress,
                               @NotBlank String city, String imageUrl,
                               Double pickupLatitude, Double pickupLongitude) {
        public DonationInput toInput() {
        	return new DonationInput(title, description, category, quantity, unit, expiryDate,
        	        pickupAddress, city, imageUrl, pickupLatitude, pickupLongitude);
        }
    }

    @GetMapping
    public ResponseEntity<?> getDonations(@RequestParam(required = false) String city) {
        return ResponseEntity.ok(donationService.getAvailableDonations(city));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> getMyDonations() {
        return ResponseEntity.ok(donationService.getMyDonations());
    }

    @PostMapping
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> addDonation(@Valid @RequestBody DonationForm form) {
        return ResponseEntity.status(HttpStatus.CREATED).body(donationService.addDonation(form.toInput()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> updateDonation(@PathVariable Long id, @Valid @RequestBody DonationForm form) {
        return ResponseEntity.ok(donationService.updateDonation(id, form.toInput()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<Void> deleteDonation(@PathVariable Long id) {
        donationService.removeDonation(id);
        return ResponseEntity.noContent().build();
    }
}
