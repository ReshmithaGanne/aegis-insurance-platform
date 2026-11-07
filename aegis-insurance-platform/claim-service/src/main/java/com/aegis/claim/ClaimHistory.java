package com.aegis.claim;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="claim_history")
public class ClaimHistory {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long claimId;
 @Column(nullable=false) public String status;
 public String note; public String actor;
 public Instant changedAt=Instant.now();
 public ClaimHistory(){}
 public ClaimHistory(Long id,String status,String note,String actor){this.claimId=id;this.status=status;this.note=note;this.actor=actor;}
}