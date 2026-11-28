package com.aegis.approval;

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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Approval Service Integration Tests")
class ApprovalControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired ApprovalRepository repo;

    private static final String SECRET = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes";

    @BeforeEach
    void clean() { repo.deleteAll(); }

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

    private Long seedDecision(Long claimId, String decision) {
        ApprovalDecision d = new ApprovalDecision();
        d.claimId = claimId;
        d.decision = decision;
        d.reason = "Test reason";
        d.reviewer = "adjuster@test.com";
        return repo.save(d).id;
    }

    // ─── GET /approvals/pending ───────────────────────────────────────────────────

    @Test
    @DisplayName("GET /approvals/pending — 401 without token")
    void pendingUnauthorized() throws Exception {
        mvc.perform(get("/approvals/pending"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /approvals/pending — 403 Forbidden for POLICYHOLDER")
    void pendingForbiddenPolicyholder() throws Exception {
        mvc.perform(get("/approvals/pending")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isForbidden());
    }

    // ─── GET /approvals/claim/{id} ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /approvals/claim/{id} — 200 returns decision list")
    void getDecisions() throws Exception {
        seedDecision(42L, "APPROVED");
        seedDecision(42L, "REQUIRES_INFORMATION");

        mvc.perform(get("/approvals/claim/42")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("GET /approvals/claim/{id} — 200 empty list for unknown claim")
    void getDecisionsEmpty() throws Exception {
        mvc.perform(get("/approvals/claim/999")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET /approvals/claim/{id} — 401 without token")
    void getDecisionsUnauthorized() throws Exception {
        mvc.perform(get("/approvals/claim/1"))
            .andExpect(status().isUnauthorized());
    }

    // ─── GET /approvals/claim/{id}/history ───────────────────────────────────────

    @Test
    @DisplayName("GET /approvals/claim/{id}/history — same as decisions endpoint")
    void historyEndpoint() throws Exception {
        seedDecision(55L, "REJECTED");

        mvc.perform(get("/approvals/claim/55/history")
                .header("Authorization", "Bearer " + makeToken("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].decision").value("REJECTED"));
    }

    // ─── POST /approvals/claim/{id}/decision ─────────────────────────────────────

    @Test
    @DisplayName("POST /approvals/claim/{id}/decision — 403 for POLICYHOLDER")
    void decideForbiddenPolicyholder() throws Exception {
        var body = Map.of("decision", "APPROVED", "reason", "OK", "reviewer", "adj@test.com");
        mvc.perform(post("/approvals/claim/1/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER"))
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /approvals/claim/{id}/decision — 400 on invalid decision value")
    void decideInvalidDecision() throws Exception {
        var body = Map.of("decision", "MAYBE", "reason", "OK", "reviewer", "adj@test.com");
        mvc.perform(post("/approvals/claim/1/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADJUSTER"))
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /approvals/claim/{id}/decision — 400 on blank reason")
    void decideBlankReason() throws Exception {
        var body = Map.of("decision", "APPROVED", "reason", "", "reviewer", "adj@test.com");
        mvc.perform(post("/approvals/claim/1/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADJUSTER"))
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /approvals/claim/{id}/decision — 409 on duplicate decision")
    void decideDuplicate() throws Exception {
        seedDecision(77L, "APPROVED");

        var body = Map.of("decision", "REJECTED", "reason", "Second attempt", "reviewer", "adj@test.com");
        mvc.perform(post("/approvals/claim/77/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADJUSTER"))
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("This claim already has an approval decision"));
    }

    @Test
    @DisplayName("POST /approvals/claim/{id}/decision — 401 without token")
    void decideUnauthorized() throws Exception {
        var body = Map.of("decision", "APPROVED", "reason", "OK", "reviewer", "adj@test.com");
        mvc.perform(post("/approvals/claim/1/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isUnauthorized());
    }

    // ─── Repository state ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Decision persisted correctly in repository")
    void decisionPersisted() {
        seedDecision(100L, "APPROVED");
        assertThat(repo.existsByClaimId(100L)).isTrue();
        var decisions = repo.findByClaimIdOrderByDecidedAtAsc(100L);
        assertThat(decisions).hasSize(1);
        assertThat(decisions.get(0).decision).isEqualTo("APPROVED");
        assertThat(decisions.get(0).reviewer).isEqualTo("adjuster@test.com");
    }
}
