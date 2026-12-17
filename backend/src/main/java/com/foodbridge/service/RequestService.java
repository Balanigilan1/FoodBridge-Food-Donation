package com.foodbridge.service;

import com.foodbridge.model.*; 
import com.foodbridge.repo.DonationRepository;
import com.foodbridge.repo.FoodRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class RequestService {
    private final FoodRequestRepository requestRepository;
    private final DonationRepository donationRepository;
    private final CurrentUser currentUser;

    public RequestService(FoodRequestRepository requestRepository, DonationRepository donationRepository,
                          CurrentUser currentUser) {
        this.requestRepository = requestRepository;
        this.donationRepository = donationRepository;
        this.currentUser = currentUser;
    }
               
    public Map<String, Object> requestFood(Long donationId, String message) {
        Donation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donation not found"));
        if (!donation.isAvailable() || donation.getExpiryDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Donation is unavailable");
        }
        User receiver = currentUser.get();
        if (donation.getDonor().getId().equals(receiver.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot request your own donation");
        }
        if (requestRepository.existsByDonationIdAndReceiverIdAndStatusIn(donationId, receiver.getId(),
                List.of(RequestStatus.PENDING, RequestStatus.APPROVED))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have an active request");
        } 
        FoodRequest request = new FoodRequest();
        request.setDonation(donation);
        request.setReceiver(receiver);
        request.setMessage(message == null ? "" : message);
        return toResponse(requestRepository.save(request));
    }

    public List<Map<String, Object>> getMyRequests() {
        return requestRepository.findByReceiverIdOrderByCreatedAtDesc(currentUser.get().getId())
                .stream().map(this::toResponse).toList();
    }

    public List<Map<String, Object>> getRequestsForMyDonations() {
        return requestRepository.findByDonationDonorIdOrderByCreatedAtDesc(currentUser.get().getId())
                .stream().map(this::toResponse).toList();
    }

    public Map<String, Object> changeStatus(Long requestId, String status) {
        FoodRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!request.getDonation().getDonor().getId().equals(currentUser.get().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot update this request");
        } 
        RequestStatus newStatus;
        try {
            newStatus = RequestStatus.valueOf(status);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid request status");
        }
        if (newStatus != RequestStatus.APPROVED && newStatus != RequestStatus.REJECTED
                && newStatus != RequestStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid request status");
        }
        request.setStatus(newStatus);
        if (newStatus == RequestStatus.APPROVED) {
            request.getDonation().setAvailable(false);
            donationRepository.save(request.getDonation());
        }
        return toResponse(requestRepository.save(request));
    }
                   
    private Map<String, Object> toResponse(FoodRequest request) {
        return Map.of(
                "id", request.getId(),
                "donationId", request.getDonation().getId(),
                "donationTitle", request.getDonation().getTitle(),
                "quantity", request.getDonation().getQuantity(),
                "unit", request.getDonation().getUnit(),
                "receiverName", request.getReceiver().getFullName(),
                "receiverEmail", request.getReceiver().getEmail(),
                "status", request.getStatus(),
                "message", request.getMessage() == null ? "" : request.getMessage(),
                "createdAt", request.getCreatedAt()
        );
    }
}
