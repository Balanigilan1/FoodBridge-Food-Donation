package com.foodbridge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.BOTH;

    @Column(nullable = false)
    private boolean emailVerified;

    private Integer age;
    
    private String phone;

    @Column(length = 1000)
    private String address;

    private Double latitude;
    
    private Double longitude;

    @Column(nullable = false)
    private String accountStatus = "PENDING_VERIFICATION";

    private LocalDateTime deactivationAt;
    
    private LocalDateTime createdAt = LocalDateTime.now();

	public User(String fullName, String email, String password, Integer age, String phone) {
		
		this.fullName = fullName;
		this.email = email;
		this.password = password;
		this.age = age;
		this.phone = phone;
	}
	
	public User() {
	}

	public Long getId() { return id; }
	
    public String getFullName() { return fullName; }
    
    public void setFullName(String value) { fullName = value; }
    
    public String getEmail() { return email; }
    
    public void setEmail(String value) { email = value; }
    
    public String getPassword() { return password; }
    
    public void setPassword(String value) { password = value; }
    
    public Role getRole() { return role; }
    
    public void setRole(Role value) { role = value; }
    
    public boolean isEmailVerified() { return emailVerified; }
    
    public void setEmailVerified(boolean value) { emailVerified = value; }
    
    public Integer getAge() { return age; }
    
    public void setAge(Integer value) { age = value; }
    
    public String getPhone() { return phone; }
    
    public void setPhone(String value) { phone = value; }
    
    public String getAddress() { return address; }
    
    public void setAddress(String value) { address = value; }
    
    public Double getLatitude() { return latitude; }
    
    public void setLatitude(Double value) { latitude = value; }
    
    public Double getLongitude() { return longitude; }
    
    public void setLongitude(Double value) { longitude = value; }
    
    public String getAccountStatus() { return accountStatus; }
    
    public void setAccountStatus(String value) { accountStatus = value; }
    
    public LocalDateTime getDeactivationAt() { return deactivationAt; }
    
    public void setDeactivationAt(LocalDateTime value) { deactivationAt = value; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
}
