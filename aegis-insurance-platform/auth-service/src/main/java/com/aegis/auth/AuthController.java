package com.aegis.auth;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
@RestController @RequestMapping("/auth") @Validated
public class AuthController {
 private final UserRepository users;
 private final PasswordEncoder encoder = new BCryptPasswordEncoder();
 private final String secret = System.getenv().getOrDefault("JWT_SECRET","AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes");
 public AuthController(UserRepository users) { this.users=users; }
 public record RegisterRequest(@NotBlank String fullName,@Email @NotBlank String email,@Size(min=8) String password,@Pattern(regexp="POLICYHOLDER|ADJUSTER|ADMIN") String role) {}
 public record LoginRequest(@Email @NotBlank String email,@NotBlank String password) {}
 @PostMapping("/register") public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest r) {
   if(users.existsByEmail(r.email().toLowerCase())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Email already registered");
   UserAccount u=new UserAccount(); u.fullName=r.fullName(); u.email=r.email().toLowerCase(); u.passwordHash=encoder.encode(r.password()); u.role=(r.role()==null||r.role().isBlank())?"POLICYHOLDER":r.role();
   users.save(u); return ResponseEntity.status(201).body(Map.of("id",u.id,"email",u.email,"fullName",u.fullName,"role",u.role));
 }
 @PostMapping("/login") public Map<String,Object> login(@Valid @RequestBody LoginRequest r) {
   UserAccount u=users.findByEmail(r.email().toLowerCase()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password"));
   if(!encoder.matches(r.password(),u.passwordHash)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password");
   Instant now=Instant.now(); SecretKey key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
   String token=Jwts.builder().subject(u.email).claim("role",u.role).issuedAt(java.util.Date.from(now)).expiration(java.util.Date.from(now.plus(60,ChronoUnit.MINUTES))).signWith(key).compact();
   return Map.of("token",token,"tokenType","Bearer","expiresInSeconds",3600,"user",Map.of("id",u.id,"email",u.email,"fullName",u.fullName,"role",u.role));
 }
 @GetMapping("/me") public Map<String,Object> me(@RequestHeader(value="Authorization",required=false) String auth) {
   if(auth==null || !auth.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Bearer token required");
   try { var claims=Jwts.parser().verifyWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).build().parseSignedClaims(auth.substring(7)).getPayload();
     UserAccount u=users.findByEmail(claims.getSubject()).orElseThrow(); return Map.of("id",u.id,"email",u.email,"fullName",u.fullName,"role",u.role);
   } catch(Exception e) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid or expired token"); }
 }
}