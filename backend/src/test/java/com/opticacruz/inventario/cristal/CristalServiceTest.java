package com.opticacruz.inventario.cristal;

import com.opticacruz.inventario.armazon.OrigenMovimiento;
import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.marca.MarcaRepository;
import com.opticacruz.inventario.marca.MarcaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CristalServiceTest {

    @Mock
    private CristalRepository cristalRepository;

    @Mock
    private MovimientoCristalRepository movimientoCristalRepository;

    @Mock
    private MarcaService marcaService;

    @Mock
    private MarcaRepository marcaRepository;

    private CristalService cristalService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(null, null, null, null, new AppProperties.Inventario(1));
        cristalService = new CristalService(
                cristalRepository,
                movimientoCristalRepository,
                marcaService,
                marcaRepository,
                props
        );
    }

    @Test
    void crear_ordenaTratamientosYRegistraMovimientoInicial() {
        when(marcaService.resolverOpcionalParaCristal(null)).thenReturn(null);
        when(cristalRepository.existsActivoBySku(
                eq("ORGANICO"),
                eq(new BigDecimal("1.61")),
                eq("BLANCO"),
                eq("AR,FILTRO_AZUL"),
                eq(new BigDecimal("-2.00")),
                eq(new BigDecimal("-1.00")),
                eq((short) 70),
                isNull(),
                eq("BlueDemo"),
                isNull()
        )).thenReturn(false);
        when(cristalRepository.save(any(Cristal.class))).thenAnswer(inv -> {
            Cristal c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 10L);
            return c;
        });

        CristalRequest req = new CristalRequest(
                null,
                MaterialCristal.ORGANICO,
                new BigDecimal("1.61"),
                BaseOptica.BLANCO,
                List.of("filtro_azul", "AR", "ar"),
                new BigDecimal("-2.00"),
                new BigDecimal("-1.00"),
                (short) 70,
                "BlueDemo",
                3200L,
                28000L,
                4,
                null
        );

        CristalDTO dto = cristalService.crear(req, "admin_test", OrigenMovimiento.CREACION, null);

        assertThat(dto.id()).isEqualTo(10L);
        assertThat(dto.tratamientos()).containsExactly("AR", "FILTRO_AZUL");
        assertThat(dto.tipoOptico()).isEqualTo(TipoOptico.COMBINADO);
        verify(movimientoCristalRepository).save(any(MovimientoCristal.class));
    }

    @Test
    void crear_dioptriaNoMultiploDeCuartoLanza400() {
        when(marcaService.resolverOpcionalParaCristal(null)).thenReturn(null);

        CristalRequest req = new CristalRequest(
                null,
                MaterialCristal.ORGANICO,
                new BigDecimal("1.56"),
                BaseOptica.BLANCO,
                List.of(),
                new BigDecimal("-1.30"),
                BigDecimal.ZERO,
                null,
                "",
                1000L,
                null,
                2,
                null
        );

        assertThatThrownBy(() -> cristalService.crear(req, "admin_test", OrigenMovimiento.CREACION, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getCodigo()).isEqualTo("DIOPTRIA_NO_CUARTO");
                });
    }

    @Test
    void buscar_conTransposicionOpticaCalculaEquivalenteYMarcaFlag() {
        Cristal directo = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.61"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-2.00"), new BigDecimal("-1.00"), (short) 70, "Directo", 3000, 25000L, 4);
        ReflectionTestUtils.setField(directo, "id", 1L);

        Cristal transpuesto = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.61"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-3.00"), new BigDecimal("1.00"), (short) 70, "Transpuesto", 3100, 26000L, 2);
        ReflectionTestUtils.setField(transpuesto, "id", 2L);

        when(cristalRepository.buscarPorReceta(
                eq(new BigDecimal("-2.00")),
                eq(new BigDecimal("-1.00")),
                eq(new BigDecimal("-3.00")),
                eq(new BigDecimal("1.00")),
                isNull(), isNull(), isNull(), isNull(), isNull(),
                eq("AR"),
                eq(false),
                isNull(),
                eq(40)
        )).thenReturn(List.of(directo, transpuesto));

        List<CristalDTO> resultados = cristalService.buscar(
                new BigDecimal("-2.00"),
                new BigDecimal("-1.00"),
                true,
                null, null, null, null, null,
                List.of("AR"),
                false,
                null,
                null
        );

        assertThat(resultados).hasSize(2);
        assertThat(resultados.get(0).coincidenciaTranspuesta()).isFalse();
        assertThat(resultados.get(1).coincidenciaTranspuesta()).isTrue();
    }

    @Test
    void ajustarStock_parMenosDosRegistraMovimiento() {
        Cristal actualizado = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-1.50"), BigDecimal.ZERO, (short) 70, "", 1200, 14000L, 4);
        ReflectionTestUtils.setField(actualizado, "id", 7L);

        when(cristalRepository.ajustarStockAtomico(7L, -2)).thenReturn(1);
        when(cristalRepository.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(actualizado));

        CristalDTO result = cristalService.ajustarStock(7L, -2, "operadora", OrigenMovimiento.MANUAL, "Receta 1 par");

        assertThat(result.stock()).isEqualTo(4);
        ArgumentCaptor<MovimientoCristal> captor = ArgumentCaptor.forClass(MovimientoCristal.class);
        verify(movimientoCristalRepository).save(captor.capture());
        assertThat(captor.getValue().getDelta()).isEqualTo(-2);
        assertThat(captor.getValue().getStockResultante()).isEqualTo(4);
    }

    @Test
    void ajustarStock_stockInsuficienteLanza409() {
        Cristal actual = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of(), new BigDecimal("1.00"), BigDecimal.ZERO, null, "", 800, null, 1);
        ReflectionTestUtils.setField(actual, "id", 8L);

        when(cristalRepository.ajustarStockAtomico(8L, -2)).thenReturn(0);
        when(cristalRepository.findByIdAndActivoTrue(8L)).thenReturn(Optional.of(actual));

        assertThatThrownBy(() -> cristalService.ajustarStock(8L, -2, "operadora", OrigenMovimiento.MANUAL, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCodigo()).isEqualTo("STOCK_INSUFICIENTE");
                });
    }

    @Test
    void obtenerBalance_agrupaCorrectamentePorFamilia() {
        Cristal c1 = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-1.00"), BigDecimal.ZERO, null, "", 1200, 12000L, 6);
        Cristal c2 = new Cristal(null, MaterialCristal.ORGANICO, new BigDecimal("1.56"), BaseOptica.BLANCO,
                List.of("AR"), new BigDecimal("-2.00"), BigDecimal.ZERO, null, "", 1200, 12000L, 4);
        Cristal c3 = new Cristal(null, MaterialCristal.POLICARBONATO, new BigDecimal("1.59"), BaseOptica.BLANCO,
                List.of("AR", "FILTRO_AZUL"), new BigDecimal("-3.00"), new BigDecimal("-1.00"), null, "", 3000, 28000L, 2);
        Cristal c4 = new Cristal(null, MaterialCristal.MINERAL, null, BaseOptica.BLANCO,
                List.of(), BigDecimal.ZERO, new BigDecimal("0.75"), null, "", 900, null, 0);

        when(cristalRepository.findByActivoTrueOrderByMaterialAscBaseOpticaAscEsferaAscCilindroAsc())
                .thenReturn(List.of(c1, c2, c3, c4));

        BalanceCristalesResponse balance = cristalService.obtenerBalance();

        assertThat(balance.totalSkus()).isEqualTo(4);
        assertThat(balance.totalUnidades()).isEqualTo(12);
        assertThat(balance.valorizacionCostoTotalClp()).isEqualTo(18000L);
        assertThat(balance.valorizacionVentaTotalClp()).isEqualTo(176000L);
        assertThat(balance.sinStockCount()).isEqualTo(1);
        assertThat(balance.stockBajoCount()).isEqualTo(1);
        assertThat(balance.familias()).hasSize(3);
        assertThat(balance.familias().get(0).skus()).isEqualTo(2);
        assertThat(balance.familias().get(0).unidades()).isEqualTo(10);
        assertThat(balance.familias().get(0).valorizacionCostoClp()).isEqualTo(12000L);
    }
}
