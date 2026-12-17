package com.foodbridge.repo;

import com.foodbridge.model.DeactivatedUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeactivatedUserRepository extends JpaRepository<DeactivatedUser, Long> {
    boolean existsBySourceUserId(Long sourceUserId);
}
