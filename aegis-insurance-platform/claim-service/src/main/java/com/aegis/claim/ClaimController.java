package com.aegis.claim;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;

@RestController @RequestMapping("/claims") @Validated
public class ClaimController {

    private final ClaimRepository repo;
    private final ClaimHistoryRepository history;
    private final RestClient http;
    private final ServiceTokenProvider serviceTokenProvider;

    public ClaimController(ClaimRepository r, ClaimHistoryRepository h,
                           RestClient.Builder builder, ServiceTokenProvider stp) {
        repo = r;
        history = h;
        this.http = builder.build();
        this.serviceTokenProvider = stp;
    }

    public record ClaimRequest(
        @NotNull Long policyId,
        @NotNull Long policyholderId,
        @NotBlank String claimType,
        @NotNull LocalDate incidentDate,
        @NotNull @DecimalMin("0.01") BigDecimal claimAmount,
        @NotBlank @Size(max = 2000) String incidentDescription) {}

    @PostMapping
    public ResponseEntity<?> submit(@Valid @RequestBody ClaimRequest r) {
        if (repo.existsByPolicyIdAndIncidentDateAndPolicyholderId(r.policyId(), r.incidentDate(), r.policyholderId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A claim already exists for this policyholder, policy and incident date");

        Map check;
        try {
            check = http.get()
                .uri("http://POLICY-SERVICE/policies/{id}/validate?incidentDate={date}&amount={amount}",
                    r.policyId(), r.incidentDate(), r.claimAmount())
                .header("Authorization", "Bearer " + serviceTokenProvider.getServiceToken())
                .retrieve()
                .body(Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Policy service unavailable; retry later");
        }

        if (check == null || !Boolean.TRUE.equals(check.get("valid")))
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Policy is not eligible: " + (check == null ? "validation failed" : check.get("reason")));

        Claim c = new Claim();
        c.claimNumber = "CLM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        c.policyId = r.policyId();
        c.policyholderId = r.policyholderId();
        c.claimType = r.claimType();
        c.incidentDate = r.incidentDate();
        c.claimAmount = r.claimAmount();
        c.incidentDescription = r.incidentDescription();
        c = repo.save(c);
        history.save(new ClaimHistory(c.id, "SUBMITTED",
            "Claim submitted and policy eligibility validated", "SYSTEM"));

        return ResponseEntity.created(URI.create("/claims/" + c.id)).body(c);
    }

    @GetMapping
    public List<Claim> all() { return repo.findAll(); }

    @GetMapping("/my-claims")
    public List<Claim> mine(@RequestParam Long policyholderId) {
        return repo.findByPolicyholderId(policyholderId);
    }

    @GetMapping("/{id}")
    public Claim get(@PathVariable Long id) {
        return repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));
    }

    @GetMapping("/{id}/history")
    public List<ClaimHistory> history(@PathVariable Long id) {
        get(id);
        return this.history.findByClaimIdOrderByChangedAtAsc(id);
    }

    @PatchMapping("/{id}/status")
    public Claim status(@PathVariable Long id,
                        @RequestParam String status,
                        @RequestParam(required = false) String reason) {
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "APPROVED", "REJECTED", "REQUIRES_INFORMATION").contains(status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status");

        Claim c = get(id);
        if (Set.of("APPROVED", "REJECTED").contains(c.status))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Finalized claims cannot be changed");

        c.status = status;
        if ("REJECTED".equals(status)) c.rejectionReason = reason;
        c = repo.save(c);
        history.save(new ClaimHistory(c.id, status, reason, "APPROVAL-SERVICE"));
        return c;
    }
}
