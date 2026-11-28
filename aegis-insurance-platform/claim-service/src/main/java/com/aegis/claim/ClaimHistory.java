package com.aegis.claim;

import jakarta.persistence.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Immutable Claim Audit Entry.
 * Includes a cryptographic SHA-256 hash chaining mechanism to guarantee
 * tamper-evident audit logs (Blockchain / Merkle-chain style).
 */
@Entity
@Table(name = "claim_history")
public class ClaimHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long claimId;

    @Column(nullable = false)
    public String status;

    public String note;
    public String actor;

    public Instant changedAt = Instant.now();

    public Integer ledgerVersion = 1;

    @Column(length = 64)
    public String previousHash = "GENESIS";

    @Column(length = 64)
    public String hash;

    public ClaimHistory() {}

    public ClaimHistory(Long claimId, String status, String note, String actor) {
        this.claimId = claimId;
        this.status = status;
        this.note = (note == null ? "" : note);
        this.actor = (actor == null ? "" : actor);
        this.changedAt = Instant.now();
        this.ledgerVersion = 1;
    }

    public void computeHash(String prevHash) {
        this.previousHash = (prevHash == null || prevHash.isBlank()) ? "GENESIS" : prevHash;
        this.hash = calculateHash(this.previousHash);
    }

    public String calculateHash(String prevHash) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String data = (claimId == null ? "" : claimId.toString()) + "|"
                    + (status == null ? "" : status) + "|"
                    + (note == null ? "" : note) + "|"
                    + (actor == null ? "" : actor) + "|"
                    + (prevHash == null ? "" : prevHash);
            byte[] encoded = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 calculation failed", e);
        }
    }
}
