package com.ledgerflow.security;

import com.ledgerflow.user.Role;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static JwtService createService() {
        JwtProperties props = new JwtProperties();
        props.setSecret("ledgerflow-test-signing-key-with-more-than-256-bits-of-entropy");
        props.setExpirationMs(3600000L);
        return new JwtService(props);
    }

    @Test
    void generatesAndParsesJwtClaims() {
        JwtService jwtService = createService();
        UUID userId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();

        String token = jwtService.generateToken(userId, tenantId, "admin@ledgerflow.test", Role.ADMIN);
        JwtClaims claims = jwtService.parseToken(token);

        assertThat(claims.userId()).isEqualTo(userId);
        assertThat(claims.tenantId()).isEqualTo(tenantId);
        assertThat(claims.email()).isEqualTo("admin@ledgerflow.test");
        assertThat(claims.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = createService();
        String token = jwtService.generateToken(UUID.randomUUID(), UUID.randomUUID(), "a@b.test", Role.MEMBER);
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        assertThatThrownBy(() -> jwtService.parseToken(tampered))
                .isInstanceOf(JwtException.class);
    }
}
