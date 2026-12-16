package com.opticacruz.inventario;

import com.opticacruz.inventario.armazon.ArmazonController;
import com.opticacruz.inventario.armazon.ArmazonDTO;
import com.opticacruz.inventario.armazon.ArmazonService;
import com.opticacruz.inventario.auth.AuthController;
import com.opticacruz.inventario.auth.JwtAuthenticationFilter;
import com.opticacruz.inventario.auth.JwtService;
import com.opticacruz.inventario.auth.OperatorAuthService;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.config.GlobalExceptionHandler;
import com.opticacruz.inventario.config.HealthController;
import com.opticacruz.inventario.config.RateLimitFilter;
import com.opticacruz.inventario.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {HealthController.class, AuthController.class, ArmazonController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RateLimitFilter.class,
        GlobalExceptionHandler.class
})
@EnableConfigurationProperties(AppProperties.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-only-jwt-secret-key-with-at-least-32-bytes-length",
        "app.jwt.expiration-days=90",
        "app.cors.allowed-origins=http://localhost:5173"
})
class SecurityAndWebLayerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ArmazonService armazonService;

    @MockitoBean
    private OperatorAuthService operatorAuthService;

    @Test
    void healthEndpoint_isPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void protectedEndpoint_withoutJwtReturns401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/armazones/buscar"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void protectedEndpoint_withValidJwtReturnsResults() throws Exception {
        String token = jwtService.generateToken("admin_test", "ADMIN").token();
        when(armazonService.buscar("solis", null)).thenReturn(List.of(
                new ArmazonDTO(1L, "Solis", "SL-3025", "Negro", 49990, 5, "Demo", true, 0, Instant.now())
        ));

        mockMvc.perform(get("/api/armazones/buscar")
                        .param("q", "solis")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].marca").value("Solis"))
                .andExpect(jsonPath("$[0].precio").value(49990));
    }

    @Test
    void authMe_withValidJwtReturnsCurrentUser() throws Exception {
        String token = jwtService.generateToken("operadora_test", "OPERATOR").token();

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("operadora_test"))
                .andExpect(jsonPath("$.rol").value("OPERATOR"));
    }

    @Test
    void createArmazon_invalidPayloadReturns400ValidationProblemDetail() throws Exception {
        String token = jwtService.generateToken("admin_test", "ADMIN").token();

        mockMvc.perform(post("/api/armazones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"marca":"","codigoModelo":"","precio":-10,"stock":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores.marca").exists())
                .andExpect(jsonPath("$.errores.precio").exists());
    }
}
