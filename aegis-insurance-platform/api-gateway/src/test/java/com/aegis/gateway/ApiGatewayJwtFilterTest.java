package com.aegis.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@DisplayName("API Gateway JWT Filter Test")
class ApiGatewayJwtFilterTest {

    @Autowired
    private JwtGlobalFilter jwtGlobalFilter;

    private static final String SECRET = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes";

    private String createValidToken(String email, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    @DisplayName("Public path /api/auth/login is allowed without token")
    void publicPathAllowed() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        boolean[] filterChainInvoked = {false};
        jwtGlobalFilter.filter(exchange, ex -> {
            filterChainInvoked[0] = true;
            return Mono.empty();
        }).block();

        assertThat(filterChainInvoked[0]).isTrue();
    }

    @Test
    @DisplayName("Protected path /api/policies without token returns 401 UNAUTHORIZED")
    void protectedPathWithoutTokenUnauthorized() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/policies").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        jwtGlobalFilter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Protected path with invalid token returns 401 UNAUTHORIZED")
    void protectedPathWithInvalidTokenUnauthorized() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/policies")
                .header("Authorization", "Bearer invalid-token-string")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        jwtGlobalFilter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Protected path with valid token passes and adds headers")
    void protectedPathWithValidTokenAllowed() {
        String token = createValidToken("test@example.com", "ADJUSTER");
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/policies")
                .header("Authorization", "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        boolean[] filterChainInvoked = {false};
        jwtGlobalFilter.filter(exchange, ex -> {
            filterChainInvoked[0] = true;
            assertThat(ex.getRequest().getHeaders().getFirst("X-Auth-User")).isEqualTo("test@example.com");
            assertThat(ex.getRequest().getHeaders().getFirst("X-Auth-Role")).isEqualTo("ADJUSTER");
            return Mono.empty();
        }).block();

        assertThat(filterChainInvoked[0]).isTrue();
    }
}
