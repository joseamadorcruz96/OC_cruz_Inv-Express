package com.opticacruz.inventario.voz;

import com.opticacruz.inventario.armazon.ArmazonDTO;
import com.opticacruz.inventario.armazon.ArmazonService;
import com.opticacruz.inventario.armazon.MaterialArmazon;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
import com.opticacruz.inventario.armazon.TipoArmazon;
import com.opticacruz.inventario.armazon.UbicacionArmazon;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VozServiceTest {

    @Mock
    private GeminiVoiceParser geminiVoiceParser;

    @Mock
    private ArmazonService armazonService;

    private VozService vozService;

    private final ArmazonDTO solisNegro = new ArmazonDTO(
            10L, 1L, "Solis", "SL-3025", "Negro Mate 54mm", 49990, 14500, 5,
            UbicacionArmazon.SALA_VENTA, TipoArmazon.OPTICO, MaterialArmazon.ACETATO, "Demo", true, 1, Instant.now()
    );

    @BeforeEach
    void setUp() {
        vozService = new VozService(geminiVoiceParser, armazonService);
    }

    @Test
    void procesarComando_restarEnModoSeguroDevuelvePreviewSinMutar() {
        when(geminiVoiceParser.interpretar("vendí un solis 3025 negro"))
                .thenReturn(new VozIntentDTO(AccionVoz.RESTAR, "Solis", "3025", "negro", null, 1, null));
        when(armazonService.buscar("Solis 3025 negro", 3)).thenReturn(List.of(solisNegro));

        VozResponse response = vozService.procesarComando("vendí un solis 3025 negro", false, "operadora_test");

        assertThat(response.ejecutado()).isFalse();
        assertThat(response.requiereConfirmacion()).isTrue();
        assertThat(response.accion()).isEqualTo(AccionVoz.RESTAR);
        assertThat(response.armazon()).isEqualTo(solisNegro);
        assertThat(response.mensajeConfirmacion()).contains("Descontar 1 unidad(es)").contains("quedaría en 4");
        verify(armazonService, never()).ajustarStock(any(), eq(-1), any(), any(), any());
    }

    @Test
    void procesarComando_sumarConEjecutarTrueAplicaAjuste() {
        ArmazonDTO actualizado = new ArmazonDTO(
                10L, 1L, "Solis", "SL-3025", "Negro Mate 54mm", 49990, 14500, 8,
                UbicacionArmazon.SALA_VENTA, TipoArmazon.OPTICO, MaterialArmazon.ACETATO, "Demo", true, 2, Instant.now()
        );
        when(geminiVoiceParser.interpretar("llegaron 3 solis 3025 negro"))
                .thenReturn(new VozIntentDTO(AccionVoz.SUMAR, "Solis", "3025", "negro", null, 3, null));
        when(armazonService.buscar("Solis 3025 negro", 3)).thenReturn(List.of(solisNegro));
        when(armazonService.ajustarStock(eq(10L), eq(3), eq("admin_test"), eq(OrigenMovimiento.VOZ), any()))
                .thenReturn(actualizado);

        VozResponse response = vozService.procesarComando("llegaron 3 solis 3025 negro", true, "admin_test");

        assertThat(response.ejecutado()).isTrue();
        assertThat(response.requiereConfirmacion()).isFalse();
        assertThat(response.armazon().stock()).isEqualTo(8);
    }

    @Test
    void procesarComando_consultarRespondeDirectoSinConfirmacion() {
        when(geminiVoiceParser.interpretar("cuanto cuesta el solis 3025"))
                .thenReturn(new VozIntentDTO(AccionVoz.CONSULTAR, "Solis", "3025", null, null, 1, null));
        when(armazonService.buscar("Solis 3025", 3)).thenReturn(List.of(solisNegro));

        VozResponse response = vozService.procesarComando("cuanto cuesta el solis 3025", false, "admin_test");

        assertThat(response.ejecutado()).isTrue();
        assertThat(response.requiereConfirmacion()).isFalse();
        assertThat(response.mensajeConfirmacion()).contains("49.990").contains("5 unidad(es)");
    }

    @Test
    void procesarComando_desconocidaRetornaMensajeAmigable() {
        when(geminiVoiceParser.interpretar("hola buenas tardes"))
                .thenReturn(new VozIntentDTO(AccionVoz.DESCONOCIDA, null, null, null, null, 1, null));

        VozResponse response = vozService.procesarComando("hola buenas tardes", false, "admin_test");

        assertThat(response.ejecutado()).isFalse();
        assertThat(response.requiereConfirmacion()).isFalse();
        assertThat(response.accion()).isEqualTo(AccionVoz.DESCONOCIDA);
    }
}
