package com.foodbridge.repo;

import com.foodbridge.model.RegistrationOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RegistrationOtpRepository extends JpaRepository<RegistrationOtp, Long> {
	
    Optional<RegistrationOtp> findFirstByUserIdAndUsedFalseOrderByIdDesc(Long userId);
    void deleteByUserId(Long userId);
    
    RegistrationOtp findByEmail(String email);
    
    boolean existsByEmail(String email);
}
