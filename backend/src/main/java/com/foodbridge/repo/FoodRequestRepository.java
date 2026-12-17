
package com.foodbridge.repo;
import com.foodbridge.model.FoodRequest; 
import org.springframework.data.jpa.repository.JpaRepository; 
import java.util.*;

public interface FoodRequestRepository extends JpaRepository<FoodRequest,Long>{
	
 List<FoodRequest> findByReceiverIdOrderByCreatedAtDesc(Long id);
 
 List<FoodRequest> findByDonationDonorIdOrderByCreatedAtDesc(Long id);
 
 boolean existsByDonationIdAndReceiverIdAndStatusIn(Long donationId,Long receiverId,Collection<com.foodbridge.model.RequestStatus> statuses);
}
