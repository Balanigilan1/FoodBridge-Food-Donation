
package com.foodbridge.repo;

import com.foodbridge.model.Donation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DonationRepository extends JpaRepository<Donation, Long> {

    // Existing query: preserve compatibility with the current DonationService.
    List<Donation> findByAvailableTrueAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(
            LocalDate date
    );

    // New query: receiver browsing excludes permanently expired donations.
    List<Donation> findByAvailableTrueAndExpiredFalseAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(
            LocalDate date
    );

    // Existing query: get all donations belonging to a donor.
    List<Donation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    // New query: find donations whose expiry date has completely passed.
    // The scheduler can use this to mark them permanently expired.
    List<Donation> findByExpiredFalseAndExpiryDateBefore(LocalDate date);
}
