package com.redsalud.andina.seguridad;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey key;
    private final Duration lifetime;

    public JwtService(@Value("${redsalud.seguridad.jwt-secret}") String secret,
                      @Value("${redsalud.seguridad.token-lifetime:PT30M}") Duration lifetime) {
        if (secret.length() < 32) {
            throw new IllegalArgumentException("redsalud.seguridad.jwt-secret debe tener al menos 32 caracteres");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.lifetime = lifetime;
    }

    public String emitir(String actor, String rol, String centro) {
        Instant ahora = Instant.now();
        return Jwts.builder().subject(actor).issuer("redsalud-local")
                .claim("rol", rol).claim("centro", centro == null ? "" : centro)
                .issuedAt(Date.from(ahora)).expiration(Date.from(ahora.plus(lifetime)))
                .signWith(key).compact();
    }

    public Claims validar(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}
