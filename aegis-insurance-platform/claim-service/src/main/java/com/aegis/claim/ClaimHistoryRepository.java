package com.aegis.claim;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ClaimHistoryRepository extends JpaRepository<ClaimHistory,Long>{List<ClaimHistory> findByClaimIdOrderByChangedAtAsc(Long id);}