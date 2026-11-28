package com.aegis.approval;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Generates a long-lived service-to-service JWT token so that approval-service
 * can call claim-service with a valid SERVICE role token.
 */
@Component
public class ServiceTokenProvider {

    @Value("${jwt.secret:AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes}")
    private String jwtSecret;

    private volatile String cachedToken;
    private volatile Instant tokenExpiry = Instant.EPOCH;

    public String getServiceToken() {
        if (cachedToken == null || Instant.now().isAfter(tokenExpiry.minus(5, ChronoUnit.MINUTES))) {
            Instant now = Instant.now();
            Instant exp = now.plus(23, ChronoUnit.HOURS);
            cachedToken = Jwts.builder()
                    .subject("approval-service")
                    .claim("role", "SERVICE")
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(exp))
                    .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                    .compact();
            tokenExpiry = exp;
        }
        return cachedToken;
    }
}
