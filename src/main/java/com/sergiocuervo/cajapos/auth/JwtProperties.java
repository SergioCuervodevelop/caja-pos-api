package com.sergiocuervo.cajapos.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * @param secret     clave para firmar los tokens (HS256): mínimo 32 bytes
 * @param expiration duración del token; por defecto un turno de 8 horas
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration expiration) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) debe tener al menos 32 caracteres");
        }
        if (expiration == null) {
            expiration = Duration.ofHours(8);
        }
    }
}
