package com.foodbridge.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
public class PasswordResetToken {
	
 @Id 
 @GeneratedValue(strategy=GenerationType.IDENTITY) 
 private Long id;
 
 @Column(nullable=false,unique=true,length=100) 
 private String token;
 
 @ManyToOne(optional=false) 
 private User user;
 
 @Column(nullable=false) 
 private LocalDateTime expiresAt;
 
 private boolean used=false;
 
 protected PasswordResetToken(){
	 
 }
 
 public PasswordResetToken(String token,User user,LocalDateTime expiresAt){
	 this.token=token;
	 this.user=user;
	 this.expiresAt=expiresAt;
	 }
 
 public String getToken(){return token;} 
 
 public User getUser(){return user;}
 
 public LocalDateTime getExpiresAt(){return expiresAt;} 
 
 public boolean isUsed(){return used;} 
 
 public void setUsed(boolean v){used=v;}
}
