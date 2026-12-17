package com.foodbridge.controller;

import com.foodbridge.service.RequestService; 
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class RequestController {
    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    public record RequestMessage(String message) { 
    	
    }
    public record StatusUpdate(String status) { 
    	  
    }

    @PostMapping("/donations/{id}/requests")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> requestFood(@PathVariable Long id, @RequestBody RequestMessage body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.requestFood(id, body == null ? "" : body.message()));
    }
    
    @GetMapping("/requests/mine")
    @PreAuthorize("hasRole('RECEIVER')")
    public ResponseEntity<?> getMyRequests() {
        return ResponseEntity.ok(requestService.getMyRequests());
    }

    @GetMapping("/requests/for-my-donations")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> getIncomingRequests() {
        return ResponseEntity.ok(requestService.getRequestsForMyDonations());
    }

    @PatchMapping("/requests/{id}/status")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<?> updateRequestStatus(@PathVariable Long id, @RequestBody StatusUpdate body) {
        return ResponseEntity.ok(requestService.changeStatus(id, body == null ? "" : body.status()));
    }
}
