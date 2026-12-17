
package com.foodbridge.repo;
import com.foodbridge.model.*; 
import org.springframework.data.jpa.repository.JpaRepository; 
import java.util.*;

public interface DonationRepository extends JpaRepository<Donation,Long>{
	
 List<Donation> findByAvailableTrueAndExpiryDateGreaterThanEqualOrderByCreatedAtDesc(java.time.LocalDate date);
 
 List<Donation> findByDonorIdOrderByCreatedAtDesc(Long donorId);
}
