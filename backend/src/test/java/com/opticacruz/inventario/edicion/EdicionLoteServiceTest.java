package com.opticacruz.inventario.edicion;

import com.opticacruz.inventario.armazon.Armazon;
import com.opticacruz.inventario.armazon.ArmazonRepository;
import com.opticacruz.inventario.armazon.MaterialArmazon;
import com.opticacruz.inventario.armazon.MovimientoStock;
import com.opticacruz.inventario.armazon.MovimientoStockRepository;
import com.opticacruz.inventario.armazon.TipoArmazon;
import com.opticacruz.inventario.armazon.UbicacionArmazon;
import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.cristal.BaseOptica;
import com.opticacruz.inventario.cristal.Cristal;
import com.opticacruz.inventario.cristal.CristalRepository;
import com.opticacruz.inventario.cristal.MaterialCristal;
import com.opticacruz.inventario.cristal.MovimientoCristal;
import com.opticacruz.inventario.cristal.MovimientoCristalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EdicionLoteServiceTest {

    @Mock private BorradorEdicionRepository borradorRepository;
    @Mock private LoteModificacionRepository loteRepository;
    @Mock private LoteModificacionDetalleRepository detalleRepository;
    @Mock private CristalRepository cristalRepository;
    @Mock private MovimientoCristalRepository movimientoCristalRepository;
    @Mock private ArmazonRepository armazonRepository;
    @Mock private MovimientoStockRepository movimientoStockRepository;

    private EdicionLoteService service;

    @BeforeEach
    void setUp() {
        service = new EdicionLoteService(
                borradorRepository,
                loteRepository,
                detalleRepository,
                cristalRepository,
                movimientoCristalRepository,
                armazonRepository,
                movimientoStockRepository
        );
    }

    @Test
    void aplicarLoteCristales_actualizaExistenteYCreaCeldaNuevaYBorraBorrador() {
        Cristal existente = new Cristal(
                null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-1.00"), BigDecimal.ZERO, null, "", 1200, 12000L, 4
        );
        ReflectionTestUtils.setField(existente, "id", 10L);

        when(cristalRepository.findByIdAndActivoTrue(10L)).thenReturn(Optional.of(existente));
        when(cristalRepository.save(any(Cristal.class))).thenAnswer(inv -> {
            Cristal c = inv.getArgument(0);
            if (c.getId() == null) ReflectionTestUtils.setField(c, "id", 99L);
            return c;
        });
        when(loteRepository.save(any(LoteModificacion.class))).thenAnswer(inv -> {
            LoteModificacion l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 500L);
            return l;
        });
        when(detalleRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        LoteCristalesRequest req = new LoteCristalesRequest(
                MaterialCristal.ORGANICO,
                BaseOptica.BLANCO,
                List.of("AR"),
                new BigDecimal("1.56"),
                Map.of("material", "ORGANICO"),
                "Conteo rápido",
                List.of(
                        new LoteCristalItemRequest(10L, new BigDecimal("-1.00"), BigDecimal.ZERO, -1, null, null),
                        new LoteCristalItemRequest(null, new BigDecimal("-1.25"), new BigDecimal("-0.50"), 2, 15000L, 1400L)
                )
        );

        LoteModificacionCompletoDTO res = service.aplicarLoteCristales(req, "operadora");

        assertThat(res.lote().id()).isEqualTo(500L);
        assertThat(res.lote().totalItemsModificados()).isEqualTo(2);
        assertThat(res.lote().deltaNeto()).isEqualTo(1);
        assertThat(res.detalles()).hasSize(2);
        assertThat(res.detalles().get(0).estadoAnterior()).containsEntry("stock", 4);
        assertThat(res.detalles().get(0).estadoPosterior()).containsEntry("stock", 3);
        assertThat(res.detalles().get(1).estadoAnterior()).isNull();
        assertThat(res.detalles().get(1).estadoPosterior()).containsEntry("stock", 2);

        verify(borradorRepository).deleteByUsuarioAndAmbito("operadora", AmbitoEdicion.CRISTALES);
    }

    @Test
    void aplicarLoteArmazones_capturaSnapshotYActualizaStock() {
        Armazon arm = new Armazon(1L, "Solis", "SL-1", "Negro", 45000, 12000, 5,
                UbicacionArmazon.SALA_VENTA, TipoArmazon.OPTICO, MaterialArmazon.ACETATO, "Demo");
        ReflectionTestUtils.setField(arm, "id", 20L);

        when(armazonRepository.findByIdAndActivoTrue(20L)).thenReturn(Optional.of(arm));
        when(armazonRepository.save(any(Armazon.class))).thenAnswer(inv -> inv.getArgument(0));
        when(loteRepository.save(any(LoteModificacion.class))).thenAnswer(inv -> {
            LoteModificacion l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 600L);
            return l;
        });
        when(detalleRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        LoteArmazonesRequest req = new LoteArmazonesRequest(
                Map.of("marcaId", 1L),
                "Inventario sala",
                List.of(new LoteArmazonItemRequest(20L, 2, 48000L, null, null, null))
        );

        LoteModificacionCompletoDTO res = service.aplicarLoteArmazones(req, "admin");

        assertThat(res.lote().deltaNeto()).isEqualTo(2);
        assertThat(res.detalles().get(0).estadoAnterior()).containsEntry("stock", 5).containsEntry("precio", 45000L);
        assertThat(res.detalles().get(0).estadoPosterior()).containsEntry("stock", 7).containsEntry("precio", 48000L);
        verify(borradorRepository).deleteByUsuarioAndAmbito("admin", AmbitoEdicion.ARMAZONES);
        verify(movimientoStockRepository).save(any(MovimientoStock.class));
    }

    @Test
    void revertirLote_restauraSnapshotAnteriorYMarcaRevertido() {
        LoteModificacion lote = new LoteModificacion(
                AmbitoEdicion.CRISTALES, "admin", Map.of(), 1, 2, "Test"
        );
        ReflectionTestUtils.setField(lote, "id", 700L);

        Cristal actual = new Cristal(
                null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-1.00"), BigDecimal.ZERO, null, "", 1500, 16000L, 6
        );
        ReflectionTestUtils.setField(actual, "id", 10L);

        LoteModificacionDetalle det = new LoteModificacionDetalle(
                lote, 10L, "ORGANICO AR -1.00/0.00",
                Map.of("stock", 4, "costo", 1200L, "precioVenta", 12000L, "activo", true),
                Map.of("stock", 6, "costo", 1500L, "precioVenta", 16000L, "activo", true),
                2, 4, 6
        );

        when(loteRepository.findById(700L)).thenReturn(Optional.of(lote));
        when(detalleRepository.findByLoteIdOrderByIdAsc(700L)).thenReturn(List.of(det));
        when(cristalRepository.findById(10L)).thenReturn(Optional.of(actual));
        when(loteRepository.save(any(LoteModificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        LoteModificacionDTO reverted = service.revertirLote(700L, "admin");

        assertThat(reverted.revertido()).isTrue();
        assertThat(reverted.revertidoPor()).isEqualTo("admin");
        assertThat(actual.getStock()).isEqualTo(4);
        assertThat(actual.getCostoClp()).isEqualTo(1200L);
        assertThat(actual.getPrecioVentaClp()).isEqualTo(12000L);
        verify(movimientoCristalRepository).save(any(MovimientoCristal.class));
    }

    @Test
    void revertirLote_yaRevertidoLanza409() {
        LoteModificacion lote = new LoteModificacion(AmbitoEdicion.ARMAZONES, "admin", Map.of(), 1, 1, null);
        lote.setRevertido(true);
        ReflectionTestUtils.setField(lote, "id", 701L);
        when(loteRepository.findById(701L)).thenReturn(Optional.of(lote));

        assertThatThrownBy(() -> service.revertirLote(701L, "admin"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
