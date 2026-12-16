package com.opticacruz.inventario.armazon;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArmazonServiceTest {

    @Mock
    private ArmazonRepository armazonRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    private ArmazonService armazonService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(null, null, null, null, new AppProperties.Inventario(1));
        armazonService = new ArmazonService(armazonRepository, movimientoStockRepository, props);
    }

    @Test
    void ajustarStock_atomicSuccessRecordsMovimiento() {
        Armazon updated = new Armazon("Solis", "SL-3025", "Negro 54mm", 49990, 4, "Demo");
        when(armazonRepository.ajustarStockAtomico(1L, -1)).thenReturn(1);
        when(armazonRepository.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(updated));

        ArmazonDTO result = armazonService.ajustarStock(1L, -1, "admin_test", OrigenMovimiento.MANUAL, "Venta sala");

        assertThat(result.stock()).isEqualTo(4);
        ArgumentCaptor<MovimientoStock> captor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(captor.capture());
        assertThat(captor.getValue().getDelta()).isEqualTo(-1);
        assertThat(captor.getValue().getStockResultante()).isEqualTo(4);
        assertThat(captor.getValue().getOrigen()).isEqualTo(OrigenMovimiento.MANUAL);
    }

    @Test
    void ajustarStock_negativeStockThrowsConflict() {
        Armazon current = new Armazon("Solis", "SL-3025", "Negro 54mm", 49990, 0, "Demo");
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
        when(armazonRepository.existsActivoByIdentidad("Solis", "SL-3025", "Negro", null)).thenReturn(true);

        ArmazonRequest request = new ArmazonRequest("Solis", "SL-3025", "Negro", 49990L, 2, "Demo", null);
        assertThatThrownBy(() -> armazonService.crear(request, "admin_test", OrigenMovimiento.CREACION, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCodigo()).isEqualTo("ARMAZON_DUPLICADO"));
    }

    @Test
    void obtenerBalance_calculatesTotalsAndStockAlerts() {
        Armazon a1 = new Armazon("Solis", "SL-1", "Negro", 50000, 3, "Prov A");
        Armazon a2 = new Armazon("Nordik", "NK-2", "Azul", 40000, 1, "Prov B");
        Armazon a3 = new Armazon("Vento", "VT-3", "Gris", 60000, 0, "Prov A");

        when(armazonRepository.findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc())
                .thenReturn(List.of(a1, a2, a3));

        BalanceResponse balance = armazonService.obtenerBalance();

        assertThat(balance.totalModelos()).isEqualTo(3);
        assertThat(balance.totalUnidades()).isEqualTo(4);
        assertThat(balance.valorizacionTotalClp()).isEqualTo(190000L);
        assertThat(balance.sinStockCount()).isEqualTo(1);
        assertThat(balance.stockBajoCount()).isEqualTo(1);
    }
}
