package com.aegis.policy;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
@Entity @Table(name="policies", indexes=@Index(columnList="policyNumber", unique=true))
public class Policy {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,unique=true) public String policyNumber;
 @Column(nullable=false) public Long policyholderId;
 @NotBlank public String policyType;
 @Column(nullable=false,precision=15,scale=2) public BigDecimal coverageAmount;
 @Column(nullable=false,precision=15,scale=2) public BigDecimal premiumAmount;
 @Column(nullable=false) public LocalDate startDate;
 @Column(nullable=false) public LocalDate endDate;
 @Column(nullable=false) public String status="ACTIVE";
 public Instant createdAt=Instant.now(); public Instant updatedAt=Instant.now();
 @PreUpdate void updateTime(){updatedAt=Instant.now();}
}