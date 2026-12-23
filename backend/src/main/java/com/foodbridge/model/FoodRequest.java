
package com.foodbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "food_requests")
public class FoodRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Donation donation;

    @ManyToOne(optional = false)
    private User receiver;

    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(length = 800)
    private String message;

    private LocalDateTime createdAt = LocalDateTime.now();

    // Receiver's confirmed pickup appointment
    private LocalDate pickupScheduledDate;

    private LocalTime pickupScheduledTime;

    // Exact time when the receiver confirms the pickup appointment
    private LocalDateTime pickupScheduleConfirmedAt;

    // Pickup OTP verification
    private String pickupOtpHash;

    // Encrypted OTP for receiver to view after donor generates it
    private String pickupOtpEncrypted;

    private LocalDateTime otpExpiryTime;

    private boolean otpVerified = false;

    private int otpAttempts = 0;

    public Long getId() {
        return id;
    }

    public Donation getDonation() {
        return donation;
    }

    public void setDonation(Donation v) {
        donation = v;
    }

    public User getReceiver() {
        return receiver;
    }

    public void setReceiver(User v) {
        receiver = v;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus v) {
        status = v;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String v) {
        message = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDate getPickupScheduledDate() {
        return pickupScheduledDate;
    }

    public void setPickupScheduledDate(LocalDate pickupScheduledDate) {
        this.pickupScheduledDate = pickupScheduledDate;
    }

    public LocalTime getPickupScheduledTime() {
        return pickupScheduledTime;
    }

    public void setPickupScheduledTime(LocalTime pickupScheduledTime) {
        this.pickupScheduledTime = pickupScheduledTime;
    }

    public LocalDateTime getPickupScheduleConfirmedAt() {
        return pickupScheduleConfirmedAt;
    }

    public void setPickupScheduleConfirmedAt(
            LocalDateTime pickupScheduleConfirmedAt) {
        this.pickupScheduleConfirmedAt = pickupScheduleConfirmedAt;
    }

    public String getPickupOtpHash() {
        return pickupOtpHash;
    }

    public void setPickupOtpHash(String pickupOtpHash) {
        this.pickupOtpHash = pickupOtpHash;
    }

    public LocalDateTime getOtpExpiryTime() {
        return otpExpiryTime;
    }

    public void setOtpExpiryTime(LocalDateTime otpExpiryTime) {
        this.otpExpiryTime = otpExpiryTime;
    }

    public boolean isOtpVerified() {
        return otpVerified;
    }

    public void setOtpVerified(boolean otpVerified) {
        this.otpVerified = otpVerified;
    }

    public int getOtpAttempts() {
        return otpAttempts;
    }

    public void setOtpAttempts(int otpAttempts) {
        this.otpAttempts = otpAttempts;
    }

    public String getPickupOtpEncrypted() {
        return pickupOtpEncrypted;
    }

    public void setPickupOtpEncrypted(String pickupOtpEncrypted) {
        this.pickupOtpEncrypted = pickupOtpEncrypted;
    }
}
