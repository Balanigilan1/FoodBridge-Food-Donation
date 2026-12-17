package com.foodbridge.service;

import com.foodbridge.model.DeactivatedUser;  
import com.foodbridge.model.User;
import com.foodbridge.repo.DeactivatedUserRepository;
import com.foodbridge.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class UserAccountService {
    private static final String ACTIVE = "ACTIVE";
    private static final String PENDING = "DEACTIVATION_PENDING";
    private static final String DEACTIVATED = "DEACTIVATED";

    private final UserRepository users;
    private final DeactivatedUserRepository archive;
    private final CurrentUser currentUser;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(UserRepository users, DeactivatedUserRepository archive,
                              CurrentUser currentUser, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.archive = archive;
        this.currentUser = currentUser;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProfile() {
        return profileResponse(currentUser.get());
    }

    @Transactional
    public Map<String, Object> updateProfile(ProfileUpdate request) {
        User user = currentUser.get();
        ensureAccountUsable(user);
        if (request.fullName() == null || request.fullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is required");
        }
        if (request.age() == null || request.age() < 1 || request.age() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid age");
        }
        if (request.phone() == null || !request.phone().matches("\\d{10}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phone number must contain exactly 10 digits");
        }
        if (request.address() == null || request.address().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Address is required");
        }

        user.setFullName(request.fullName().trim());
        user.setAge(request.age());
        user.setPhone(request.phone().trim());
        user.setAddress(request.address().trim());
        users.save(user);
        return profileResponse(user);
    }

    @Transactional
    public Map<String, Object> requestDeactivation() {
        User user = currentUser.get();
        if (DEACTIVATED.equals(user.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This account is already deactivated");
        }
        if (!PENDING.equals(user.getAccountStatus())) {
            user.setAccountStatus(PENDING);
            user.setDeactivationAt(LocalDateTime.now().plusHours(24));
            users.save(user);
        }
        return profileResponse(user);
    }

    @Transactional
    public Map<String, Object> cancelDeactivation() {
        User user = currentUser.get();
        if (!PENDING.equals(user.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "There is no pending deactivation to cancel");
        }
        user.setAccountStatus(ACTIVE);
        user.setDeactivationAt(null);
        users.save(user);
        return profileResponse(user);
    }

    @Transactional
    public void archiveIfDue(User user, LocalDateTime now) {
        if (!PENDING.equals(user.getAccountStatus()) || user.getDeactivationAt() == null
                || user.getDeactivationAt().isAfter(now)) {
            return;
        }

        if (!archive.existsBySourceUserId(user.getId())) {
            archive.save(new DeactivatedUser(user));
        }
        user.setFullName("Deactivated user");
        user.setEmail("deactivated+" + user.getId() + "@accounts.foodbridge.invalid");
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setEmailVerified(false);
        user.setAge(null);
        user.setPhone(null);
        user.setAddress(null);
        user.setLatitude(null);
        user.setLongitude(null);
        user.setAccountStatus(DEACTIVATED);
        user.setDeactivationAt(null);
        users.save(user);
    }

    private void ensureAccountUsable(User user) {
        if (!ACTIVE.equals(user.getAccountStatus()) && !PENDING.equals(user.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is not active");
        }
    }

    private Map<String, Object> profileResponse(User user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getId());
        result.put("fullName", user.getFullName());
        result.put("email", user.getEmail());
        result.put("age", user.getAge());
        result.put("phone", user.getPhone());
        result.put("address", user.getAddress());
        result.put("role", user.getRole().name());
        result.put("accountStatus", user.getAccountStatus());
        result.put("deactivationAt", user.getDeactivationAt());
        return result;
    }

    public record ProfileUpdate(String fullName, Integer age, String phone, String address) { }
}
