package com.opticacruz.inventario.armazon;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.marca.Marca;
import com.opticacruz.inventario.marca.MarcaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArmazonServiceTest {

    @Mock
    private ArmazonRepository armazonRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    @Mock
    private MarcaService marcaService;

    private ArmazonService armazonService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(null, null, null, null, new AppProperties.Inventario(1));
        armazonService = new ArmazonService(armazonRepository, movimientoStockRepository, marcaService, props);
    }

    @Test
    void ajustarStock_atomicSuccessRecordsMovimiento() {
        Armazon updated = new Armazon(1L, "Solis", "SL-3025", "Negro 54mm", 49990, 14000, 4, UbicacionArmazon.SALA_VENTA, "Demo");
        when(armazonRepository.ajustarStockAtomico(1L, -1)).thenReturn(1);
        when(armazonRepository.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(updated));

        ArmazonDTO result = armazonService.ajustarStock(1L, -1, "admin_test", OrigenMovimiento.MANUAL, "Venta sala");

        assertThat(result.stock()).isEqualTo(4);
        assertThat(result.marcaId()).isEqualTo(1L);
        assertThat(result.ubicacion()).isEqualTo(UbicacionArmazon.SALA_VENTA);
        ArgumentCaptor<MovimientoStock> captor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(captor.capture());
        assertThat(captor.getValue().getDelta()).isEqualTo(-1);
        assertThat(captor.getValue().getStockResultante()).isEqualTo(4);
        assertThat(captor.getValue().getOrigen()).isEqualTo(OrigenMovimiento.MANUAL);
    }

    @Test
    void ajustarStock_negativeStockThrowsConflict() {
        Armazon current = new Armazon(1L, "Solis", "SL-3025", "Negro 54mm", 49990, 14000, 0, UbicacionArmazon.SALA_VENTA, "Demo");
        when(armazonRepository.ajustarStockAtomico(1L, -1)).thenReturn(0);
        when(armazonRepository.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> armazonService.ajustarStock(1L, -1, "admin_test", OrigenMovimiento.MANUAL, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCodigo()).isEqualTo("STOCK_INSUFICIENTE");
                });
    }

    @Test
    void ajustarStock_zeroDeltaThrowsBadRequest() {
        assertThatThrownBy(() -> armazonService.ajustarStock(1L, 0, "admin_test", OrigenMovimiento.MANUAL, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void crear_duplicateThrowsConflict() {
        Marca solis = new Marca("Solis", true, false, false);
        ReflectionTestUtils.setField(solis, "id", 1L);
        when(marcaService.resolverParaArmazon(1L, "Solis")).thenReturn(solis);
        when(armazonRepository.existsActivoByIdentidad(1L, "SL-3025", "Negro", "SALA_VENTA", null)).thenReturn(true);

        ArmazonRequest request = new ArmazonRequest(
                1L, "Solis", "SL-3025", "Negro", 49990L, 14000L, 2,
                UbicacionArmazon.SALA_VENTA, TipoArmazon.OPTICO, MaterialArmazon.ACETATO, "Demo", null
        );
        assertThatThrownBy(() -> armazonService.crear(request, "admin_test", OrigenMovimiento.CREACION, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCodigo()).isEqualTo("ARMAZON_DUPLICADO"));
    }

    @Test
    void obtenerBalance_calculatesTotalsCostoAndStockAlerts() {
        Armazon a1 = new Armazon(1L, "Solis", "SL-1", "Negro", 50000, 15000, 3, UbicacionArmazon.SALA_VENTA, "Prov A");
        Armazon a2 = new Armazon(2L, "Nordik", "NK-2", "Azul", 40000, 12000, 1, UbicacionArmazon.BODEGA, "Prov B");
        Armazon a3 = new Armazon(3L, "Vento", "VT-3", "Gris", 60000, 20000, 0, UbicacionArmazon.SALA_VENTA, "Prov A");

        when(armazonRepository.findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc())
                .thenReturn(List.of(a1, a2, a3));

        BalanceResponse balance = armazonService.obtenerBalance();

        assertThat(balance.totalModelos()).isEqualTo(3);
        assertThat(balance.totalUnidades()).isEqualTo(4);
        assertThat(balance.valorizacionTotalClp()).isEqualTo(190000L);
        assertThat(balance.valorizacionCostoTotalClp()).isEqualTo(57000L);
        assertThat(balance.sinStockCount()).isEqualTo(1);
        assertThat(balance.stockBajoCount()).isEqualTo(1);
    }
}
