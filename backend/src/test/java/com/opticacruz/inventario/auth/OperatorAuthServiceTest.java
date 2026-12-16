package com.opticacruz.inventario.auth;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperatorAuthServiceTest {

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private OperatorAuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        String adminHash = passwordEncoder.encode("clave-admin-test");
        String operatorHash = passwordEncoder.encode("clave-operadora-test");

        AppProperties props = new AppProperties(
                null,
                new AppProperties.Jwt("test-only-jwt-secret-key-with-at-least-32-bytes-length", 90),
                new AppProperties.Operators("admin_test", adminHash, "operadora_test", operatorHash),
                null,
                null
        );

        jwtService = new JwtService(props);
        jwtService.init();

        authService = new OperatorAuthService(props, passwordEncoder, jwtService);
        authService.init();
    }

    @Test
    void login_validCredentialsReturnsJwtAndRole() {
        LoginResponse adminResp = authService.login(new LoginRequest("admin_test", "clave-admin-test"));
        assertThat(adminResp.rol()).isEqualTo("ADMIN");
        assertThat(adminResp.tipo()).isEqualTo("Bearer");
        assertThat(adminResp.token()).isNotBlank();

        LoginResponse opResp = authService.login(new LoginRequest("OPERADORA_TEST", "clave-operadora-test"));
        assertThat(opResp.rol()).isEqualTo("OPERATOR");
        assertThat(opResp.usuario()).isEqualTo("operadora_test");
    }

    @Test
    void login_wrongPasswordThrowsUnauthorized() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("admin_test", "incorrecta")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void init_plainTextPasswordFailsFast() {
        AppProperties badProps = new AppProperties(
                null,
                new AppProperties.Jwt("test-only-jwt-secret-key-with-at-least-32-bytes-length", 90),
                new AppProperties.Operators("admin_test", "texto-plano-no-valido", null, null),
                null,
                null
        );
        OperatorAuthService badService = new OperatorAuthService(badProps, passwordEncoder, jwtService);

        assertThatThrownBy(badService::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BCrypt");
    }
}
