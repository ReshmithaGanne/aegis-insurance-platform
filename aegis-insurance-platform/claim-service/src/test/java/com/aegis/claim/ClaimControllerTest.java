package com.aegis.claim;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Claim Service Integration Tests")
class ClaimControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired ClaimRepository repo;
    @Autowired ClaimHistoryRepository historyRepo;

    private static final String SECRET = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes";

    @BeforeEach
    void clean() {
        historyRepo.deleteAll();
        repo.deleteAll();
    }

    private String makeToken(String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject("user@test.com")
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private Long seedClaim(String status) {
        Claim c = new Claim();
        c.claimNumber = "CLM-TEST-" + System.nanoTime();
        c.policyId = 1L;
        c.policyholderId = 1L;
        c.claimType = "PROPERTY";
        c.incidentDate = java.time.LocalDate.of(2026, 10, 1);
        c.claimAmount = BigDecimal.valueOf(500);
        c.incidentDescription = "Test incident";
        c.status = status;
        return repo.save(c).id;
    }

    // ─── GET /claims ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /claims — 200 for ADJUSTER")
    void listClaimsAdjuster() throws Exception {
        seedClaim("SUBMITTED");
        mvc.perform(get("/claims")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /claims — 403 Forbidden for POLICYHOLDER")
    void listClaimsForbiddenPolicyholder() throws Exception {
        mvc.perform(get("/claims")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /claims — 401 without token")
    void listClaimsUnauthorized() throws Exception {
        mvc.perform(get("/claims"))
            .andExpect(status().isUnauthorized());
    }

    // ─── GET /claims/my-claims ───────────────────────────────────────────────────

    @Test
    @DisplayName("GET /claims/my-claims — returns only own claims")
    void myClaimsFiltered() throws Exception {
        seedClaim("SUBMITTED");

        mvc.perform(get("/claims/my-claims?policyholderId=1")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /claims/my-claims — empty list for unknown policyholder")
    void myClaimsEmpty() throws Exception {
        mvc.perform(get("/claims/my-claims?policyholderId=999")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    // ─── GET /claims/{id} ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /claims/{id} — 200 returns claim")
    void getById() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(get("/claims/" + id)
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    @DisplayName("GET /claims/{id} — 404 for missing claim")
    void getByIdNotFound() throws Exception {
        mvc.perform(get("/claims/99999")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("Claim not found"));
    }

    // ─── GET /claims/{id}/history ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /claims/{id}/history — returns audit trail")
    void claimHistory() throws Exception {
        Long id = seedClaim("SUBMITTED");
        historyRepo.save(new ClaimHistory(id, "SUBMITTED", "Initial", "SYSTEM"));
        historyRepo.save(new ClaimHistory(id, "UNDER_REVIEW", "Picked up", "ADJUSTER"));

        mvc.perform(get("/claims/" + id + "/history")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].status").value("SUBMITTED"))
            .andExpect(jsonPath("$[1].status").value("UNDER_REVIEW"));
    }

    // ─── PATCH /claims/{id}/status ───────────────────────────────────────────────

    @Test
    @DisplayName("PATCH /claims/{id}/status — 200 transitions to UNDER_REVIEW for ADJUSTER")
    void updateStatusToUnderReview() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status?status=UNDER_REVIEW")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));
    }

    @Test
    @DisplayName("PATCH /claims/{id}/status — 403 Forbidden for POLICYHOLDER")
    void updateStatusForbidden() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status?status=UNDER_REVIEW")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PATCH /claims/{id}/status — 400 on invalid status value")
    void updateStatusInvalid() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status?status=UNKNOWN_STATUS")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH /claims/{id}/status — 409 when finalizing an already finalized claim")
    void updateStatusFinalized() throws Exception {
        Long id = seedClaim("APPROVED");
        mvc.perform(patch("/claims/" + id + "/status?status=REJECTED")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Finalized claims cannot be changed"));
    }

    @Test
    @DisplayName("PATCH /claims/{id}/status — sets rejectionReason on REJECTED")
    void updateStatusRejectedSetsReason() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status")
                .param("status", "REJECTED")
                .param("reason", "Out of coverage")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Out of coverage"));
    }

    // ─── Repository state verification ───────────────────────────────────────────

    @Test
    @DisplayName("Status transition persisted in repository")
    void statusTransitionPersisted() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status?status=APPROVED")
                .header("Authorization", "Bearer " + makeToken("SERVICE")));

        Claim updated = repo.findById(id).orElseThrow();
        assertThat(updated.status).isEqualTo("APPROVED");
    }

    // ─── Cryptographic Hash-Chain Audit Verification ─────────────────────────────

    @Test
    @DisplayName("GET /claims/{id}/verify-audit — returns VERIFIED_INTACT for valid chain")
    void verifyAuditIntact() throws Exception {
        Long id = seedClaim("SUBMITTED");
        // Status transitions automatically generate linked SHA-256 hashes
        mvc.perform(patch("/claims/" + id + "/status")
                .param("status", "UNDER_REVIEW")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")));
        mvc.perform(patch("/claims/" + id + "/status")
                .param("status", "APPROVED")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")));

        mvc.perform(get("/claims/" + id + "/verify-audit")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("VERIFIED_INTACT"))
            .andExpect(jsonPath("$.tampered").value(false))
            .andExpect(jsonPath("$.totalEntries").value(2));
    }

    @Test
    @DisplayName("GET /claims/{id}/verify-audit — detects tampering if a record is modified in DB")
    void verifyAuditDetectsTampering() throws Exception {
        Long id = seedClaim("SUBMITTED");
        mvc.perform(patch("/claims/" + id + "/status")
                .param("status", "UNDER_REVIEW")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")));

        // Simulate unauthorized database direct alteration
        List<ClaimHistory> history = historyRepo.findByClaimIdOrderByChangedAtAsc(id);
        ClaimHistory entry = history.get(0);
        entry.note = "MALICIOUSLY_ALTERED_NOTE";
        historyRepo.save(entry);

        mvc.perform(get("/claims/" + id + "/verify-audit")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("TAMPERED"))
            .andExpect(jsonPath("$.tampered").value(true));
    }
}
