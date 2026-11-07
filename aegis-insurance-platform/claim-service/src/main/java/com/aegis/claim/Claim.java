package com.aegis.claim;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity @Table(name="claims",indexes={@Index(columnList="claimNumber",unique=true),@Index(columnList="policyholderId")})
public class Claim {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,unique=true) public String claimNumber;
 @Column(nullable=false) public Long policyId;
 @Column(nullable=false) public Long policyholderId;
 @Column(nullable=false) public String claimType;
 @Column(nullable=false) public LocalDate incidentDate;
 @Column(nullable=false,precision=15,scale=2) public BigDecimal claimAmount;
 @Column(nullable=false,length=2000) public String incidentDescription;
 @Column(nullable=false) public String status="SUBMITTED";
 public String rejectionReason;
 public Instant submittedAt=Instant.now(); public Instant updatedAt=Instant.now();
 @PreUpdate void touch(){updatedAt=Instant.now();}
}