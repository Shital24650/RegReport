package com.regreport.txn.security;

import com.regreport.txn.domain.AppUser;
import com.regreport.txn.domain.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private final SecretKey key;
    private final long expirationSeconds;

    public JwtService(JwtProperties properties) {
        if (properties.secretBase64() == null || properties.secretBase64().isBlank()) {
            throw new IllegalStateException("JWT_SECRET_BASE64 must be configured");
        }
        try {
            this.key = Keys.hmacShaKeyFor(java.util.Base64.getDecoder().decode(properties.secretBase64()));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("JWT_SECRET_BASE64 must be valid Base64 containing at least 256 bits", ex);
        }
        this.expirationSeconds = properties.expirationSeconds();
        if (expirationSeconds < 60) throw new IllegalStateException("JWT expiration must be at least 60 seconds");
    }

    public String generateToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder().subject(user.getUsername()).claim("role", user.getRole().name())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(key).compact();
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public String extractRole(String token) {
        String role = parseClaims(token).get("role", String.class);
        return Role.valueOf(role).name();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public long getExpirationSeconds() { return expirationSeconds; }
}
