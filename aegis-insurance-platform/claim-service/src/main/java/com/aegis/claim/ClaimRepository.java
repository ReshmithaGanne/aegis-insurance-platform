package com.aegis.claim;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ClaimRepository extends JpaRepository<Claim,Long>{Optional<Claim> findByClaimNumber(String n);List<Claim> findByPolicyholderId(Long id);boolean existsByPolicyIdAndIncidentDateAndPolicyholderId(Long p,java.time.LocalDate d,Long h);}