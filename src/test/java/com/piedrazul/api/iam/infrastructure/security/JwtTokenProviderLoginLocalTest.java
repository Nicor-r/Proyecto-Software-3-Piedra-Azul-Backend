package com.piedrazul.api.iam.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Observación 1: con el login local apagado, solo se aceptan tokens de Keycloak. */
class JwtTokenProviderLoginLocalTest {

    private static final String SECRETO = "01234567890123456789012345678901";

    private final JwtTokenProvider soloKeycloak =
            new JwtTokenProvider(SECRETO, new KeycloakKeyResolver(""), "", false);

    @Test
    void tokenFabricadoConElSecreto_seRechaza() {
        String tokenFabricado = Jwts.builder()
                .subject("admin@piedrazul.com")
                .claim("role", "ADMIN")
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(soloKeycloak.validateToken(tokenFabricado)).isFalse();
    }

    @Test
    void elBackendYaNoGeneraTokens() {
        assertThrows(IllegalStateException.class, () -> soloKeycloak.generateToken(null));
    }
}