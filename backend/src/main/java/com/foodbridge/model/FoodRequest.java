
package com.foodbridge.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity 
@Table(name="food_requests")
public class FoodRequest {
	
 @Id 
 @GeneratedValue(strategy=GenerationType.IDENTITY) 
 private Long id;
 
 @ManyToOne(optional=false) 
 private Donation donation;
 
 @ManyToOne(optional=false) 
 private User receiver;
 
 @Enumerated(EnumType.STRING) 
 private RequestStatus status=RequestStatus.PENDING;
 
 @Column(length=800) 
 private String message;
 
 private LocalDateTime createdAt=LocalDateTime.now();
 
 public Long getId(){return id;} 
 
 public Donation getDonation(){return donation;} 
 
 public void setDonation(Donation v){donation=v;}
 
 public User getReceiver(){return receiver;} 
 
 public void setReceiver(User v){receiver=v;}
 
 public RequestStatus getStatus(){return status;} 
 
 public void setStatus(RequestStatus v){status=v;}
 
 public String getMessage(){return message;} 
 
 public void setMessage(String v){message=v;}
 
 public LocalDateTime getCreatedAt(){return createdAt;}
}
