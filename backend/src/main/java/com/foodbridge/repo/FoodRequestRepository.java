
package com.foodbridge.repo;

import com.foodbridge.model.FoodRequest; 
import com.foodbridge.model.RequestStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FoodRequestRepository
        extends JpaRepository<FoodRequest, Long> {

    // Existing: receiver's request history.
    List<FoodRequest> findByReceiverIdOrderByCreatedAtDesc(Long id);

    // Existing: requests received by the donor.
    List<FoodRequest> findByDonationDonorIdOrderByCreatedAtDesc(Long id);

    // Existing: prevent duplicate active requests from the same receiver.
    boolean existsByDonationIdAndReceiverIdAndStatusIn(
            Long donationId,
            Long receiverId,
            Collection<RequestStatus> statuses
    );

    // Existing: find a request belonging to a particular receiver.
    Optional<FoodRequest> findByIdAndReceiverId(
            Long id,
            Long receiverId
    );

    // Existing: check whether a donation has requests in selected statuses.
    boolean existsByDonationIdAndStatusIn(
            Long donationId,
            Collection<RequestStatus> statuses
    );

    // Existing: find requests for a donation in selected statuses.
    List<FoodRequest> findByDonationIdAndStatusIn(
            Long donationId,
            Collection<RequestStatus> statuses
    );

    // Existing: find requests with one particular status.
    List<FoodRequest> findByStatus(RequestStatus status);

    // New: find requests with multiple selected statuses.
    // Useful for pickup-window expiry and rescheduling.
    List<FoodRequest> findByStatusIn(
            Collection<RequestStatus> statuses
    );
    List<FoodRequest> findByDonationIdAndStatusIn(
            Long donationId,
            List<RequestStatus> statuses
    ); 
}
