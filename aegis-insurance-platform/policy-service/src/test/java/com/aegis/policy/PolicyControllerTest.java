package com.aegis.policy;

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
import java.time.LocalDate;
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
@DisplayName("Policy Service Integration Tests")
class PolicyControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PolicyRepository repo;

    private static final String SECRET = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes";

    @BeforeEach
    void clean() { repo.deleteAll(); }

    // ─── Helpers ────────────────────────────────────────────────────────────────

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

    private Map<String, Object> policyBody(String number) {
        return Map.of(
            "policyNumber", number,
            "policyholderId", 1L,
            "policyType", "PROPERTY",
            "coverageAmount", 50000,
            "premiumAmount", 500,
            "startDate", "2026-01-01",
            "endDate", "2027-12-31"
        );
    }

    private Long createPolicy(String policyNumber, String role) throws Exception {
        var result = mvc.perform(post("/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken(role))
                .content(mapper.writeValueAsString(policyBody(policyNumber))))
            .andExpect(status().isCreated())
            .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    // ─── Create ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /policies — 201 Created by ADJUSTER")
    void createByAdjuster() throws Exception {
        mvc.perform(post("/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADJUSTER"))
                .content(mapper.writeValueAsString(policyBody("POL-001"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.policyNumber").value("POL-001"))
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /policies — 403 Forbidden for POLICYHOLDER")
    void createForbiddenForPolicyholder() throws Exception {
        mvc.perform(post("/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER"))
                .content(mapper.writeValueAsString(policyBody("POL-002"))))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /policies — 401 Unauthorized without token")
    void createUnauthorized() throws Exception {
        mvc.perform(post("/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(policyBody("POL-003"))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /policies — 400 on end date before start date")
    void createEndBeforeStart() throws Exception {
        var body = Map.of(
            "policyNumber", "POL-004",
            "policyholderId", 1L,
            "policyType", "HEALTH",
            "coverageAmount", 10000,
            "premiumAmount", 100,
            "startDate", "2027-01-01",
            "endDate", "2026-01-01"
        );
        mvc.perform(post("/policies")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADMIN"))
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }

    // ─── Read ───────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /policies — 200 paginated list for ADJUSTER")
    void listPolicies() throws Exception {
        createPolicy("POL-LIST-01", "ADJUSTER");
        createPolicy("POL-LIST-02", "ADJUSTER");

        mvc.perform(get("/policies?page=0&size=10")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("GET /policies/{id} — 200 for valid ID")
    void getById() throws Exception {
        Long id = createPolicy("POL-GET-01", "ADMIN");

        mvc.perform(get("/policies/" + id)
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    @DisplayName("GET /policies/{id} — 404 for missing ID")
    void getByIdNotFound() throws Exception {
        mvc.perform(get("/policies/99999")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("Policy not found"));
    }

    @Test
    @DisplayName("GET /policies/number/{number} — 200 returns correct policy")
    void getByNumber() throws Exception {
        createPolicy("POL-BY-NUM", "ADMIN");

        mvc.perform(get("/policies/number/POL-BY-NUM")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.policyNumber").value("POL-BY-NUM"));
    }

    // ─── Validate ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /policies/{id}/validate — valid when in coverage")
    void validateValid() throws Exception {
        Long id = createPolicy("POL-VAL-01", "ADMIN");

        mvc.perform(get("/policies/" + id + "/validate?incidentDate=2026-10-01&amount=1000")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    @DisplayName("GET /policies/{id}/validate — invalid when amount exceeds coverage")
    void validateExceedsCoverage() throws Exception {
        Long id = createPolicy("POL-VAL-02", "ADMIN");

        mvc.perform(get("/policies/" + id + "/validate?incidentDate=2026-10-01&amount=99999")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false));
    }

    @Test
    @DisplayName("GET /policies/{id}/validate — invalid when incident outside dates")
    void validateOutsideDates() throws Exception {
        Long id = createPolicy("POL-VAL-03", "ADMIN");

        mvc.perform(get("/policies/" + id + "/validate?incidentDate=2025-01-01&amount=100")
                .header("Authorization", "Bearer " + makeToken("POLICYHOLDER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false));
    }

    // ─── Update / Cancel ────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /policies/{id} — 200 full update by ADMIN")
    void updatePolicy() throws Exception {
        Long id = createPolicy("POL-UPD-01", "ADMIN");
        var updated = Map.of(
            "policyNumber", "POL-UPD-01",
            "policyholderId", 1L,
            "policyType", "VEHICLE",
            "coverageAmount", 25000,
            "premiumAmount", 300,
            "startDate", "2026-01-01",
            "endDate", "2027-12-31"
        );
        mvc.perform(put("/policies/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + makeToken("ADMIN"))
                .content(mapper.writeValueAsString(updated)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.policyType").value("VEHICLE"));
    }

    @Test
    @DisplayName("PATCH /policies/{id}/cancel — 200 sets status CANCELLED")
    void cancelPolicy() throws Exception {
        Long id = createPolicy("POL-CAN-01", "ADJUSTER");

        mvc.perform(patch("/policies/" + id + "/cancel")
                .header("Authorization", "Bearer " + makeToken("ADJUSTER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    // ─── Positive assertion on repository state ─────────────────────────────────

    @Test
    @DisplayName("Creating a policy persists it in the database")
    void createPolicyPersisted() throws Exception {
        createPolicy("POL-PERSIST", "ADMIN");
        assertThat(repo.count()).isEqualTo(1);
        assertThat(repo.findByPolicyNumber("POL-PERSIST")).isPresent();
    }
}
