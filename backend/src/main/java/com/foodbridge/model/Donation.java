
package com.foodbridge.model;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity
public class Donation {
	
 @Id 
 @GeneratedValue(strategy=GenerationType.IDENTITY) 
 private Long id;
 
 @Column(nullable=false) 
 private String title;
 
 @Column(length=1200) 
 private String description;
 
 @Column(nullable=false) 
 private String category;
 
 @Column(nullable=false) 
 private Double quantity;
 
 @Column(nullable=false) 
 private String unit;
 
 @Column(nullable=false) 
 private LocalDate expiryDate;
 
 @Column(nullable=false) 
 private String pickupAddress;
 
 @Column(nullable=false) 
 private String city;
 
 private String imageUrl;
 
 private Double pickupLatitude;

 private Double pickupLongitude;
 
 @Column(nullable=false) 
 private boolean available=true;
 
 @ManyToOne(optional=false) 
 private User donor;
 
 private LocalDateTime createdAt=LocalDateTime.now();
 
 public Long getId(){return id;} 
 
 public String getTitle(){return title;} 
 
 public void setTitle(String v){title=v;}
 
 public String getDescription(){return description;} 
 
 public void setDescription(String v){description=v;}
 
 public String getCategory(){return category;} 
 
 public void setCategory(String v){ category=v;}
 
 public Double getQuantity(){return quantity;}
 
 public void setQuantity(Double v){quantity=v;}
 
 public String getUnit(){return unit;} 
 
 public void setUnit(String v){unit=v;}
 
 public LocalDate getExpiryDate(){return expiryDate;} 
 
 public void setExpiryDate(LocalDate v){expiryDate=v;}
 
 public String getPickupAddress(){return pickupAddress;}
 
 public void setPickupAddress(String v){pickupAddress=v;}
 
 public String getCity(){return city;} 
 
 public void setCity(String v){city=v;}
 
 public String getImageUrl(){return imageUrl;}
 
 public void setImageUrl(String v){imageUrl=v;}
 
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
 
 public boolean isAvailable(){return available;} 
 
 public void setAvailable(boolean v){available=v;}
 
 public User getDonor(){return donor;} 
 
 public void setDonor(User v){donor=v;}
 
 public LocalDateTime getCreatedAt(){return createdAt;}

}
