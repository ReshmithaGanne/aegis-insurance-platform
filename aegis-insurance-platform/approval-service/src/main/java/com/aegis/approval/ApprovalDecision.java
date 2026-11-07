package com.aegis.approval;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="approval_decisions",indexes=@Index(columnList="claimId"))
public class ApprovalDecision {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long claimId;
 @Column(nullable=false) public String decision;
 @Column(nullable=false,length=1500) public String reason;
 @Column(nullable=false) public String reviewer;
 public Instant decidedAt=Instant.now();
}