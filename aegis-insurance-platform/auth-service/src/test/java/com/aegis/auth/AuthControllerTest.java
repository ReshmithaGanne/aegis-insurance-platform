package com.aegis.auth;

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
@DisplayName("Auth Service Integration Tests")
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository userRepository;

    private static final String SECRET = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes";

    @BeforeEach
    void clean() {
        userRepository.deleteAll();
    }

    // ─── Register ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /auth/register — 201 Created with correct body")
    void registerSuccess() throws Exception {
        var body = Map.of("fullName", "Alice Smith", "email", "alice@test.com",
                "password", "Password1!", "role", "POLICYHOLDER");

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("alice@test.com"))
            .andExpect(jsonPath("$.role").value("POLICYHOLDER"))
            .andExpect(jsonPath("$.id").isNumber());
    }

    @Test
    @DisplayName("POST /auth/register — 409 Conflict on duplicate email")
    void registerDuplicate() throws Exception {
        var body = Map.of("fullName", "Bob", "email", "bob@test.com",
                "password", "Password1!", "role", "POLICYHOLDER");

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isCreated());

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Email already registered"));
    }

    @Test
    @DisplayName("POST /auth/register — 400 Bad Request on invalid email")
    void registerInvalidEmail() throws Exception {
        var body = Map.of("fullName", "X", "email", "not-an-email",
                "password", "Password1!", "role", "POLICYHOLDER");

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    @DisplayName("POST /auth/register — 400 on short password")
    void registerShortPassword() throws Exception {
        var body = Map.of("fullName", "X", "email", "x@test.com",
                "password", "short", "role", "POLICYHOLDER");

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /auth/register — 400 on invalid role")
    void registerInvalidRole() throws Exception {
        var body = Map.of("fullName", "X", "email", "x2@test.com",
                "password", "Password1!", "role", "SUPERUSER");

        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }

    // ─── Login ──────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /auth/login — 200 returns JWT token")
    void loginSuccess() throws Exception {
        register("carol@test.com", "Password1!", "Carol", "ADJUSTER");

        var body = Map.of("email", "carol@test.com", "password", "Password1!");

        var result = mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresInSeconds").value(3600))
            .andExpect(jsonPath("$.user.role").value("ADJUSTER"))
            .andReturn();

        String token = mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
        assertThat(token).isNotBlank();
    }

    @Test
    @DisplayName("POST /auth/login — 401 on wrong password")
    void loginWrongPassword() throws Exception {
        register("dave@test.com", "Password1!", "Dave", "POLICYHOLDER");

        var body = Map.of("email", "dave@test.com", "password", "WrongPass!");

        mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Invalid email or password"));
    }

    @Test
    @DisplayName("POST /auth/login — 401 on unknown email")
    void loginUnknownEmail() throws Exception {
        var body = Map.of("email", "nobody@test.com", "password", "Password1!");

        mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isUnauthorized());
    }

    // ─── /me ────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /auth/me — 200 returns profile for valid token")
    void meSuccess() throws Exception {
        register("eve@test.com", "Password1!", "Eve", "ADMIN");
        String token = login("eve@test.com", "Password1!");

        mvc.perform(get("/auth/me")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("eve@test.com"))
            .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("GET /auth/me — 401 without token")
    void meNoToken() throws Exception {
        mvc.perform(get("/auth/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /auth/me — 401 with tampered token")
    void meTamperedToken() throws Exception {
        mvc.perform(get("/auth/me")
                .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.tampered.sig"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /auth/me — 401 with expired token")
    void meExpiredToken() throws Exception {
        Instant past = Instant.now().minus(2, ChronoUnit.HOURS);
        String expired = Jwts.builder()
                .subject("eve@test.com")
                .claim("role", "POLICYHOLDER")
                .issuedAt(Date.from(past.minus(1, ChronoUnit.HOURS)))
                .expiration(Date.from(past))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mvc.perform(get("/auth/me")
                .header("Authorization", "Bearer " + expired))
            .andExpect(status().isUnauthorized());
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private void register(String email, String password, String name, String role) throws Exception {
        var body = Map.of("fullName", name, "email", email, "password", password, "role", role);
        mvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        var body = Map.of("email", email, "password", password);
        var result = mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
