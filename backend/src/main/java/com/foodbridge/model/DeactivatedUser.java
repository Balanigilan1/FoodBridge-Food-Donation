package com.foodbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "deactivated_users")
public class DeactivatedUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long sourceUserId;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    private boolean emailVerified;
    private Integer age;
    private String phone;

    @Column(length = 1000)
    private String address;

    private Double latitude;
    private Double longitude;
    private LocalDateTime originalCreatedAt;
    @Column(nullable = false)
    private LocalDateTime archivedAt = LocalDateTime.now();

    protected DeactivatedUser() { }

    public DeactivatedUser(User user) {
        this.sourceUserId = user.getId();
        this.fullName = user.getFullName();
        this.email = user.getEmail();
        this.role = user.getRole();
        this.emailVerified = user.isEmailVerified();
        this.age = user.getAge();
        this.phone = user.getPhone();
        this.address = user.getAddress();
        this.latitude = user.getLatitude();
        this.longitude = user.getLongitude();
        this.originalCreatedAt = user.getCreatedAt();
        this.archivedAt = LocalDateTime.now();
    }
}
