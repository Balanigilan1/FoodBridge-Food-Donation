
package com.foodbridge.model;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
public class Donation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==============================================
    // BASIC FOOD INFORMATION
    // ==============================================

    @Column(nullable = false)
    private String title;

    @Column(length = 1200)
    private String description;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private Double quantity;

    @Column(nullable = false)
    private String unit;


    // ==============================================
    // FOOD EXPIRY DATE
    // ==============================================

    /*
     * Final food expiry date.
     *
     * Example:
     * 26/12/2026
     *
     * Food remains valid throughout this date.
     * Permanent expiry occurs at:
     * 27/12/2026 00:00.
     */

    @Column(nullable = false)
    private LocalDate expiryDate;


    /*
     * Permanent expiry indicator.
     *
     * false = Food has not permanently expired.
     * true  = Food has permanently expired.
     *
     * Once true, cancellation or rescheduling
     * must never make this donation available again.
     */

    @Column(nullable = false)
    private boolean expired = false;


    // ==============================================
    // PICKUP LOCATION INFORMATION
    // ==============================================

    @Column(nullable = false)
    private String pickupAddress;

    @Column(nullable = false)
    private String city;

    private String imageUrl;

    private Double pickupLatitude;

    private Double pickupLongitude;


    // ==============================================
    // RECEIVER DISTANCE LIMIT
    // ==============================================

    /*
     * Supported radius:
     * 10 KM
     * 20 KM
     * 30 KM
     */

    @Column(nullable = false)
    private Integer pickupRadiusKm = 20;


    // ==============================================
    // DONATION AVAILABILITY
    // ==============================================

    /*
     * available = true:
     * Donation is eligible to be shown/requested
     * when its pickup window is active.
     *
     * available = false:
     * Donation is temporarily or permanently hidden.
     *
     * Examples:
     * - Donor approves a request.
     * - Pickup period ends.
     * - Donor manually disables donation.
     * - Food expires.
     *
     * The separate expired field identifies
     * permanent food expiry.
     */

    @Column(nullable = false)
    private boolean available = true;


    // ==============================================
    // DONOR INFORMATION
    // ==============================================

    @ManyToOne(optional = false)
    private User donor;


    // ==============================================
    // DONATION CREATION TIME
    // ==============================================

    /*
     * Original donation publication timestamp.
     *
     * Used for the initial 20-minute editing period.
     */

    private LocalDateTime createdAt = LocalDateTime.now();


    // ==============================================
    // PICKUP DATE AND TIME
    // ==============================================

    /*
     * pickupAvailableDate:
     * Pickup starting date.
     *
     * expiryDate:
     * Pickup ending date.
     *
     * pickupStartTime:
     * Pickup starting time.
     *
     * pickupEndTime:
     * Pickup ending time.
     */

    private LocalDate pickupAvailableDate;

    private LocalTime pickupStartTime;

    private LocalTime pickupEndTime;


    // ==============================================
    // PICKUP RESCHEDULING TIMESTAMP
    // ==============================================

    /*
     * Stores the last successful pickup
     * schedule update timestamp.
     *
     * Used for the two-minute editing period.
     */

    private LocalDateTime pickupScheduleUpdatedAt;


    // ==============================================
    // AUTOMATIC INITIALIZATION
    // ==============================================

    @PrePersist
    protected void onCreate() {

        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }

        if (pickupRadiusKm == null) {
            pickupRadiusKm = 20;
        }
    }


    // ==============================================
    // BASIC GETTERS AND SETTERS
    // ==============================================

    public Long getId() {
        return id;
    }


    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }


    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }


    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }


    public Double getQuantity() {
        return quantity;
    }

    public void setQuantity(Double quantity) {
        this.quantity = quantity;
    }


    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }


    // ==============================================
    // FOOD EXPIRY GETTERS AND SETTERS
    // ==============================================

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }


    public boolean isExpired() {
        return expired;
    }

    public void setExpired(boolean expired) {
        this.expired = expired;
    }


    // ==============================================
    // PICKUP LOCATION GETTERS AND SETTERS
    // ==============================================

    public String getPickupAddress() {
        return pickupAddress;
    }

    public void setPickupAddress(String pickupAddress) {
        this.pickupAddress = pickupAddress;
    }


    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }


    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }


    public Double getPickupLatitude() {
        return pickupLatitude;
    }

    public void setPickupLatitude(Double pickupLatitude) {
        this.pickupLatitude = pickupLatitude;
    }


    public Double getPickupLongitude() {
        return pickupLongitude;
    }

    public void setPickupLongitude(Double pickupLongitude) {
        this.pickupLongitude = pickupLongitude;
    }


    // ==============================================
    // PICKUP RADIUS GETTERS AND SETTERS
    // ==============================================

    public Integer getPickupRadiusKm() {
        return pickupRadiusKm;
    }

    public void setPickupRadiusKm(Integer pickupRadiusKm) {
        this.pickupRadiusKm = pickupRadiusKm;
    }


    // ==============================================
    // AVAILABILITY GETTERS AND SETTERS
    // ==============================================

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }


    // ==============================================
    // DONOR GETTERS AND SETTERS
    // ==============================================

    public User getDonor() {
        return donor;
    }

    public void setDonor(User donor) {
        this.donor = donor;
    }


    // ==============================================
    // CREATION TIMESTAMP
    // ==============================================

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }


    // ==============================================
    // PICKUP DATE AND TIME GETTERS AND SETTERS
    // ==============================================

    public LocalDate getPickupAvailableDate() {
        return pickupAvailableDate;
    }

    public void setPickupAvailableDate(
            LocalDate pickupAvailableDate) {

        this.pickupAvailableDate = pickupAvailableDate;
    }


    public LocalTime getPickupStartTime() {
        return pickupStartTime;
    }

    public void setPickupStartTime(
            LocalTime pickupStartTime) {

        this.pickupStartTime = pickupStartTime;
    }


    public LocalTime getPickupEndTime() {
        return pickupEndTime;
    }

    public void setPickupEndTime(
            LocalTime pickupEndTime) {

        this.pickupEndTime = pickupEndTime;
    }


    // ==============================================
    // PICKUP RESCHEDULING TIMESTAMP
    // ==============================================

    public LocalDateTime getPickupScheduleUpdatedAt() {
        return pickupScheduleUpdatedAt;
    }

    public void setPickupScheduleUpdatedAt(
            LocalDateTime pickupScheduleUpdatedAt) {

        this.pickupScheduleUpdatedAt = pickupScheduleUpdatedAt;
    }


    // ==============================================
    // PICKUP START DATETIME CALCULATION
    // ==============================================

    /*
     * Example:
     *
     * Available pickup date: 24/12/2026
     * Pickup start time:     08:35
     *
     * Result:
     * 24/12/2026 08:35
     */

    @Transient
    @JsonIgnore
    public LocalDateTime getPickupStartDateTime() {

        if (pickupAvailableDate == null
                || pickupStartTime == null) {

            return null;
        }

        return pickupAvailableDate.atTime(pickupStartTime);
    }


    // ==============================================
    // PICKUP END DATETIME CALCULATION
    // ==============================================

    /*
     * Example:
     *
     * Expiry date:       26/12/2026
     * Pickup end time:   05:23
     *
     * Result:
     * 26/12/2026 05:23
     */

    @Transient
    @JsonIgnore
    public LocalDateTime getPickupEndDateTime() {

        if (expiryDate == null
                || pickupEndTime == null) {

            return null;
        }

        return expiryDate.atTime(pickupEndTime);
    }


    // ==============================================
    // FOOD EXPIRY DATETIME CALCULATION
    // ==============================================

    /*
     * Expiry date is valid throughout the entire day.
     *
     * Example:
     *
     * Expiry date:
     * 26/12/2026
     *
     * Permanent expiry:
     * 27/12/2026 00:00
     */

    @Transient
    @JsonIgnore
    public LocalDateTime getExpiryDateTimeExclusive() {

        if (expiryDate == null) {
            return null;
        }

        return expiryDate.plusDays(1).atStartOfDay();
    }


    // ==============================================
    // PICKUP WINDOW VALIDATION
    // ==============================================

    /*
     * Pickup end datetime must be strictly later
     * than pickup start datetime.
     *
     * Same date:
     * 06:00 -> 21:22 = Valid
     *
     * Same date:
     * 21:22 -> 06:00 = Invalid
     *
     * Different dates:
     * 24/12/2026 08:35
     * ->
     * 26/12/2026 05:23 = Valid
     */

    @Transient
    @JsonIgnore
    public boolean hasValidPickupWindow() {

        LocalDateTime start = getPickupStartDateTime();

        LocalDateTime end = getPickupEndDateTime();

        if (start == null || end == null) {
            return false;
        }

        return end.isAfter(start);
    }


    // ==============================================
    // PICKUP START DETECTION
    // ==============================================

    @Transient
    @JsonIgnore
    public boolean hasPickupWindowStartedAt(
            LocalDateTime now) {

        LocalDateTime start = getPickupStartDateTime();

        return start != null
                && !now.isBefore(start);
    }


    // ==============================================
    // PICKUP END DETECTION
    // ==============================================

    /*
     * Pickup period ending does not mean
     * the food itself has expired.
     */

    @Transient
    @JsonIgnore
    public boolean hasPickupWindowEndedAt(
            LocalDateTime now) {

        LocalDateTime end = getPickupEndDateTime();

        return end != null
                && !now.isBefore(end);
    }


    // ==============================================
    // ACTIVE PICKUP WINDOW DETECTION
    // ==============================================

    /*
     * Donation can appear in the receiver browser
     * only when:
     *
     * 1. Pickup start datetime has arrived.
     * 2. Pickup end datetime has not arrived.
     * 3. Pickup window is valid.
     * 4. Food has not permanently expired.
     */

    

    // ==============================================
    // PERMANENT FOOD EXPIRY VALIDATION
    // ==============================================

    /*
     * A donation expires when either:
     *
     * 1. The expiry scheduler has permanently
     *    marked it expired.
     *
     * OR
     *
     * 2. Its expiry date has completely finished.
     *
     * This prevents a delay in scheduler execution
     * from making an expired donation visible.
     */

    @Transient
    @JsonIgnore
    public boolean isExpiredAt(LocalDateTime now) {

        if (expired) {
            return true;
        }

        LocalDateTime expiryMoment =
                getExpiryDateTimeExclusive();

        return expiryMoment != null
                && !now.isBefore(expiryMoment);
    }


    // ==============================================
    // INITIAL 20-MINUTE EDITING PERIOD
    // ==============================================

    /*
     * Initial donation editing:
     *
     * Available for 20 minutes after publication.
     */

    @Transient
    @JsonIgnore
    public boolean isInitialEditWindowActiveAt(
            LocalDateTime now) {

        if (createdAt == null
                || now.isBefore(createdAt)
                || isExpiredAt(now)) {

            return false;
        }

        return now.isBefore(createdAt.plusMinutes(20));
    }


    // ==============================================
    // RESCHEDULE TWO-MINUTE EDITING PERIOD
    // ==============================================

    /*
     * After successfully updating the pickup schedule,
     * the donor receives a new two-minute editing period.
     */

    @Transient
    @JsonIgnore
    public boolean isRescheduleEditWindowActiveAt(
            LocalDateTime now) {

        if (pickupScheduleUpdatedAt == null
                || now.isBefore(pickupScheduleUpdatedAt)
                || isExpiredAt(now)) {

            return false;
        }

        return now.isBefore(
                pickupScheduleUpdatedAt.plusMinutes(2)
        );
    }


    // ==============================================
    // PICKUP RESCHEDULING ELIGIBILITY
    // ==============================================

    /*
     * Donor can reschedule only when:
     *
     * 1. Current pickup window has ended.
     * 2. Food has not permanently expired.
     * 3. Previous two-minute editing window
     *    has finished.
     */

    @Transient
    @JsonIgnore
    public boolean canReschedulePickupAt(
            LocalDateTime now) {

        return !isExpiredAt(now)
                && hasPickupWindowEndedAt(now)
                && !isRescheduleEditWindowActiveAt(now);
    }

}
