package com.opticacruz.inventario.auth;

import com.opticacruz.inventario.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-only-jwt-secret-key-with-at-least-32-bytes-length";

    @Test
    void generateAndParseToken_validTokenReturnsPrincipal() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.Jwt(TEST_SECRET, 90),
                null,
                null,
                null
        );
        JwtService jwtService = new JwtService(props);
        jwtService.init();

        JwtService.IssuedToken issued = jwtService.generateToken("admin_test", "ADMIN");
        Optional<JwtService.AuthenticatedPrincipal> parsed = jwtService.parseToken(issued.token());

        assertThat(parsed).isPresent();
        assertThat(parsed.get().username()).isEqualTo("admin_test");
        assertThat(parsed.get().rol()).isEqualTo("ADMIN");
        assertThat(Duration.between(Instant.now(), issued.expiresAt()).toDays()).isBetween(89L, 90L);
    }

    @Test
    void parseToken_tamperedTokenReturnsEmpty() {
        AppProperties props = new AppProperties(null, new AppProperties.Jwt(TEST_SECRET, 90), null, null, null);
        JwtService jwtService = new JwtService(props);
        jwtService.init();

        assertThat(jwtService.parseToken("invalid.jwt.token")).isEmpty();
    }

    @Test
    void init_shortSecretFailsFast() {
        AppProperties props = new AppProperties(null, new AppProperties.Jwt("short", 90), null, null, null);
        JwtService jwtService = new JwtService(props);

        assertThatThrownBy(jwtService::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
