package com.opticacruz.inventario;

import com.opticacruz.inventario.armazon.ArmazonController;
import com.opticacruz.inventario.armazon.ArmazonDTO;
import com.opticacruz.inventario.armazon.ArmazonService;
import com.opticacruz.inventario.armazon.MaterialArmazon;
import com.opticacruz.inventario.armazon.TipoArmazon;
import com.opticacruz.inventario.armazon.UbicacionArmazon;
import com.opticacruz.inventario.auth.AuthController;
import com.opticacruz.inventario.auth.JwtAuthenticationFilter;
import com.opticacruz.inventario.auth.JwtService;
import com.opticacruz.inventario.auth.OperatorAuthService;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.config.GlobalExceptionHandler;
import com.opticacruz.inventario.config.HealthController;
import com.opticacruz.inventario.config.RateLimitFilter;
import com.opticacruz.inventario.config.SecurityConfig;
import com.opticacruz.inventario.cristal.BaseOptica;
import com.opticacruz.inventario.cristal.CristalController;
import com.opticacruz.inventario.cristal.CristalDTO;
import com.opticacruz.inventario.cristal.CristalService;
import com.opticacruz.inventario.cristal.MaterialCristal;
import com.opticacruz.inventario.cristal.TipoOptico;
import com.opticacruz.inventario.edicion.AmbitoEdicion;
import com.opticacruz.inventario.edicion.EdicionController;
import com.opticacruz.inventario.edicion.EdicionLoteService;
import com.opticacruz.inventario.marca.MarcaController;
import com.opticacruz.inventario.marca.MarcaDTO;
import com.opticacruz.inventario.marca.MarcaRequest;
import com.opticacruz.inventario.marca.MarcaService;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        HealthController.class,
        AuthController.class,
        ArmazonController.class,
        MarcaController.class,
        CristalController.class,
        EdicionController.class
})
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
    private MarcaService marcaService;

    @MockitoBean
    private CristalService cristalService;

    @MockitoBean
    private EdicionLoteService edicionLoteService;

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
    void protectedEndpoint_withValidJwtReturnsFilteredArmazones() throws Exception {
        String token = jwtService.generateToken("admin_test", "ADMIN").token();
        when(armazonService.buscar("solis", 1L, UbicacionArmazon.SALA_VENTA, null, null, null)).thenReturn(List.of(
                new ArmazonDTO(1L, 1L, "Solis", "SL-3025", "Negro", 49990, 14500, 5,
                        UbicacionArmazon.SALA_VENTA, TipoArmazon.OPTICO, MaterialArmazon.ACETATO, "Demo", true, 0, Instant.now())
        ));

        mockMvc.perform(get("/api/armazones/buscar")
                        .param("q", "solis")
                        .param("marcaId", "1")
                        .param("ubicacion", "SALA_VENTA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].marca").value("Solis"))
                .andExpect(jsonPath("$[0].ubicacion").value("SALA_VENTA"))
                .andExpect(jsonPath("$[0].precio").value(49990));
    }

    @Test
    void operatorCanCreateMarcaWithJwt() throws Exception {
        String token = jwtService.generateToken("operadora_test", "OPERATOR").token();
        when(marcaService.crear(any(MarcaRequest.class)))
                .thenReturn(new MarcaDTO(9L, "Aurelia", true, false, false, true));

        mockMvc.perform(post("/api/marcas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Aurelia","aplicaArmazones":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.nombre").value("Aurelia"));
    }

    @Test
    void cristalesBuscarPorReceta_withJwtReturnsResults() throws Exception {
        String token = jwtService.generateToken("operadora_test", "OPERATOR").token();
        when(cristalService.buscar(
                eq(new BigDecimal("-2.00")),
                eq(new BigDecimal("-1.00")),
                eq(true),
                isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(List.of("AR", "FILTRO_AZUL")),
                eq(false),
                isNull(),
                isNull()
        )).thenReturn(List.of(
                new CristalDTO(
                        3L, null, null, MaterialCristal.ORGANICO, new BigDecimal("1.61"),
                        BaseOptica.BLANCO, List.of("AR", "FILTRO_AZUL"),
                        new BigDecimal("-2.00"), new BigDecimal("-1.00"), TipoOptico.COMBINADO,
                        (short) 70, "BlueDemo", 3200, 29900L, 6, true, 0, Instant.now(), false
                )
        ));

        mockMvc.perform(get("/api/cristales/buscar")
                        .param("esfera", "-2.00")
                        .param("cilindro", "-1.00")
                        .param("tratamientos", "AR", "FILTRO_AZUL")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipoOptico").value("COMBINADO"))
                .andExpect(jsonPath("$[0].stock").value(6));
    }

    @Test
    void edicionHistorial_withValidJwtReturns200() throws Exception {
        String token = jwtService.generateToken("admin_test", "ADMIN").token();
        when(edicionLoteService.listarHistorial(AmbitoEdicion.CRISTALES, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/edicion/historial")
                        .param("ambito", "CRISTALES")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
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
                .andExpect(jsonPath("$.errores.marcaValida").exists())
                .andExpect(jsonPath("$.errores.precio").exists());
    }
}
