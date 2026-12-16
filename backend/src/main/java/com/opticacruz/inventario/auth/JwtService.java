package com.opticacruz.inventario.auth;

import com.opticacruz.inventario.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;

    private final AppProperties appProperties;
    private SecretKey signingKey;
    private int expirationDays;

    public JwtService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @PostConstruct
    void init() {
        String secret = appProperties.jwt() != null ? appProperties.jwt().secret() : null;
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET debe configurarse mediante variable de entorno y tener al menos 32 bytes (256 bits)."
            );
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        int configuredDays = appProperties.jwt().expirationDays();
        this.expirationDays = configuredDays > 0 ? configuredDays : 90;
    }

    public IssuedToken generateToken(String username, String rol) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(expirationDays, ChronoUnit.DAYS);

        String token = Jwts.builder()
                .subject(username)
                .claim("rol", rol)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new IssuedToken(token, expiresAt);
    }

    public Optional<AuthenticatedPrincipal> parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String subject = claims.getSubject();
            String rol = claims.get("rol", String.class);
            if (subject == null || subject.isBlank() || rol == null || rol.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedPrincipal(subject, rol));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public record IssuedToken(String token, Instant expiresAt) {}

    public record AuthenticatedPrincipal(String username, String rol) {}
}
