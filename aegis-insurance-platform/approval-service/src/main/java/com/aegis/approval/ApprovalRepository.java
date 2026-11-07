package com.aegis.approval;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ApprovalRepository extends JpaRepository<ApprovalDecision,Long>{List<ApprovalDecision> findByClaimIdOrderByDecidedAtAsc(Long id);boolean existsByClaimId(Long id);}