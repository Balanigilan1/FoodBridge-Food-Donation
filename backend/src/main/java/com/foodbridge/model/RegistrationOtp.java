package com.foodbridge.model;

import jakarta.persistence.*; 
import java.time.LocalDateTime;

@Entity
@Table(name = "registration_otps")
public class RegistrationOtp {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private User user;

    private String email;
    
    @Column(nullable = false)
    private String otpHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private int attempts;
    private boolean used;

    protected RegistrationOtp() { }

    public RegistrationOtp(String email,User user, String otpHash, LocalDateTime expiresAt) {
        this.email=email;
        this.user = user;
        this.otpHash = otpHash;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    
    public String getOtpHash() {
		return otpHash;
	}

	public void setOtpHash(String otpHash) {
		this.otpHash = otpHash;
	}

	
    public LocalDateTime getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(LocalDateTime expiresAt) {
		this.expiresAt = expiresAt;
	}

	public int getAttempts() { return attempts; }
	
    public void setAttempts(int value) { attempts = value; }
    
    public boolean isUsed() { return used; }
    
    public void setUsed(boolean value) { used = value; }

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}
}
