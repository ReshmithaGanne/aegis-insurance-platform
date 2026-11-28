package com.aegis.approval;

import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@RestController @RequestMapping("/approvals") @Validated
public class ApprovalController {

    private final ApprovalRepository repo;
    private final RestClient http;
    private final ServiceTokenProvider serviceTokenProvider;

    public ApprovalController(ApprovalRepository repo, RestClient.Builder builder,
                              ServiceTokenProvider stp) {
        this.repo = repo;
        this.http = builder.build();
        this.serviceTokenProvider = stp;
    }

    public record DecisionRequest(
        @Pattern(regexp = "APPROVED|REJECTED|REQUIRES_INFORMATION") String decision,
        @NotBlank @Size(max = 1500) String reason,
        @NotBlank String reviewer) {}

    @GetMapping("/pending")
    public List<Map> pending() {
        try {
            List<Map> claims = http.get()
                .uri("http://CLAIM-SERVICE/claims")
                .header("Authorization", "Bearer " + serviceTokenProvider.getServiceToken())
                .retrieve()
                .body(List.class);
            if (claims == null) return List.of();
            return claims.stream()
                .filter(c -> Set.of("SUBMITTED", "UNDER_REVIEW", "REQUIRES_INFORMATION")
                    .contains(c.get("status")))
                .toList();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Claim service unavailable");
        }
    }

    @GetMapping("/claim/{claimId}")
    public List<ApprovalDecision> get(@PathVariable Long claimId) {
        return repo.findByClaimIdOrderByDecidedAtAsc(claimId);
    }

    @PostMapping("/claim/{claimId}/decision")
    public ApprovalDecision decide(@PathVariable Long claimId,
                                   @Valid @RequestBody DecisionRequest r) {
        if (repo.existsByClaimId(claimId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This claim already has an approval decision");

        Map claim;
        try {
            claim = http.get()
                .uri("http://CLAIM-SERVICE/claims/{id}", claimId)
                .header("Authorization", "Bearer " + serviceTokenProvider.getServiceToken())
                .retrieve()
                .body(Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Claim not found or claim service unavailable");
        }

        if (claim == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found");

        String decision = r.decision();
        String mappedStatus = switch (decision) {
            case "APPROVED" -> "APPROVED";
            case "REJECTED" -> "REJECTED";
            default -> "REQUIRES_INFORMATION";
        };

        try {
            http.patch()
                .uri("http://CLAIM-SERVICE/claims/{id}/status?status={status}&reason={reason}",
                    claimId, mappedStatus, r.reason())
                .header("Authorization", "Bearer " + serviceTokenProvider.getServiceToken())
                .retrieve()
                .body(Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Could not update claim status; decision was not recorded");
        }

        ApprovalDecision d = new ApprovalDecision();
        d.claimId = claimId;
        d.decision = decision;
        d.reason = r.reason();
        d.reviewer = r.reviewer();
        return repo.save(d);
    }

    @GetMapping("/claim/{claimId}/history")
    public List<ApprovalDecision> history(@PathVariable Long claimId) {
        return get(claimId);
    }
}

@Configuration
class ApprovalHttpConfig {
    @Bean @LoadBalanced RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
