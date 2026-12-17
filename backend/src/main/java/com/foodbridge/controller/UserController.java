package com.foodbridge.controller;

import com.foodbridge.service.UserAccountService; 
import com.foodbridge.service.UserAccountService.ProfileUpdate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users/me")
public class UserController {
    private final UserAccountService accounts;

    public UserController(UserAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getProfile() {
        return ResponseEntity.ok(accounts.getProfile());
    }

    @PutMapping
    public ResponseEntity<Map<String, Object>> updateProfile(@RequestBody ProfileUpdate request) {
        return ResponseEntity.ok(accounts.updateProfile(request));
    }

    @PostMapping("/deactivation")
    public ResponseEntity<Map<String, Object>> requestDeactivation() {
        return ResponseEntity.ok(accounts.requestDeactivation());
    }

    @DeleteMapping("/deactivation")
    public ResponseEntity<Map<String, Object>> cancelDeactivation() {
        return ResponseEntity.ok(accounts.cancelDeactivation());
    }
}
