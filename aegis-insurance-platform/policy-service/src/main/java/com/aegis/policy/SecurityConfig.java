package com.aegis.policy;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${jwt.secret:AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes}")
    private String jwtSecret;

    @Bean
    JwtAuthenticationFilter jwtFilter() {
        return new JwtAuthenticationFilter(jwtSecret);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized"))
            )
            .addFilterBefore(jwtFilter(), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // Internal service-to-service calls are allowed with SERVICE role
                .requestMatchers(HttpMethod.GET, "/policies/*/validate").hasAnyRole("POLICYHOLDER", "ADJUSTER", "ADMIN", "SERVICE")
                .requestMatchers(HttpMethod.GET, "/policies/**").hasAnyRole("POLICYHOLDER", "ADJUSTER", "ADMIN", "SERVICE")
                .requestMatchers(HttpMethod.POST, "/policies").hasAnyRole("ADJUSTER", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/policies/**").hasAnyRole("ADJUSTER", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/policies/**").hasAnyRole("ADJUSTER", "ADMIN")
                .anyRequest().authenticated()
            )
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .build();
    }
}
