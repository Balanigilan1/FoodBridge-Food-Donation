package com.foodbridge.service;

import com.foodbridge.model.Donation;   
import com.foodbridge.repo.DonationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
public class DonationService {
    private final DonationRepository donationRepository;
    private final CurrentUser currentUser;

    public DonationService(DonationRepository donationRepository, CurrentUser currentUser) {
        this.donationRepository = donationRepository;
        this.currentUser = currentUser;
    }

    public List<Map<String, Object>> getAvailableDonations(String city) {
        return donationRepository.findByAvailableTrueAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(LocalDate.now())
                .stream()
                .filter(donation -> city == null || donation.getCity().toLowerCase().contains(city.toLowerCase()))
                .map(this::toResponse)
                .toList();
    }

    public List<Map<String, Object>> getMyDonations() {
        Long donorId = currentUser.get().getId();
        return donationRepository.findByDonorIdOrderByCreatedAtDesc(donorId)
                .stream().map(this::toResponse).toList();
    }

    public Map<String, Object> addDonation(DonationInput input) {
        Donation donation = new Donation();
        copyDetails(input, donation);
        donation.setDonor(currentUser.get());
        return toResponse(donationRepository.save(donation));
    }

    public Map<String, Object> updateDonation(Long id, DonationInput input) {
        Donation donation = findDonation(id);
        checkOwner(donation);
        if (donation.getCreatedAt().plusMinutes(20).isBefore(LocalDateTime.now())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The 20-minute editing period has expired.");
		}
        copyDetails(input, donation);
        return toResponse(donationRepository.save(donation));
    }

    public void removeDonation(Long id) {
        Donation donation = findDonation(id);
        checkOwner(donation);
        donation.setAvailable(false);
        donationRepository.save(donation);
    }
 
    private Donation findDonation(Long id) {
        return donationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donation not found"));
    }

    private void checkOwner(Donation donation) {
        if (!donation.getDonor().getId().equals(currentUser.get().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot change this donation");
        }
    }

    private void copyDetails(DonationInput input, Donation donation) {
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

        donation.setAvailable(true);
        
    }

    private Map<String, Object> toResponse(Donation donation) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", donation.getId());
        response.put("title", donation.getTitle());

        response.put("description",
                donation.getDescription() == null ? "" : donation.getDescription());

        response.put("category", donation.getCategory());
        response.put("quantity", donation.getQuantity());
        response.put("unit", donation.getUnit());
        response.put("expiryDate", donation.getExpiryDate());
        response.put("pickupAddress", donation.getPickupAddress());
        response.put("city", donation.getCity());

        response.put("imageUrl",
                donation.getImageUrl() == null ? "" : donation.getImageUrl());

        response.put("pickupLatitude", donation.getPickupLatitude());
        response.put("pickupLongitude", donation.getPickupLongitude());

        response.put("donorName", donation.getDonor().getFullName());
        response.put("available", donation.isAvailable());

        response.put("createdAtEpoch",
                donation.getCreatedAt()
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli());

        return response;
    }

    public record DonationInput(String title, String description, String category, Double quantity,
            String unit, LocalDate expiryDate, String pickupAddress, String city,
            String imageUrl, Double pickupLatitude, Double pickupLongitude) { }
}
