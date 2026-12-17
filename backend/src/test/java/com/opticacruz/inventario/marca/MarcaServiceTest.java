package com.opticacruz.inventario.marca;

import com.opticacruz.inventario.config.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarcaServiceTest {

    @Mock
    private MarcaRepository marcaRepository;

    private MarcaService marcaService;

    @BeforeEach
    void setUp() {
        marcaService = new MarcaService(marcaRepository);
    }

    @Test
    void crear_nuevaMarcaConDefaultsArmazones() {
        when(marcaRepository.findByClaveNormalizada("Solis")).thenReturn(Optional.empty());
        when(marcaRepository.save(any(Marca.class))).thenAnswer(inv -> {
            Marca m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "id", 1L);
            return m;
        });

        MarcaDTO created = marcaService.crear(new MarcaRequest("  Solis  ", null, null, null));

        assertThat(created.id()).isEqualTo(1L);
        assertThat(created.nombre()).isEqualTo("Solis");
        assertThat(created.aplicaArmazones()).isTrue();
        assertThat(created.aplicaCristales()).isFalse();
    }

    @Test
    void crear_duplicadaNormalizadaLanza409() {
        Marca existente = new Marca("Del Siena", true, false, false);
        ReflectionTestUtils.setField(existente, "id", 5L);
        when(marcaRepository.findByClaveNormalizada("Delsiena")).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> marcaService.crear(new MarcaRequest("Delsiena", true, false, false)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCodigo()).isEqualTo("MARCA_DUPLICADA");
                });
    }

    @Test
    void buscarSimilares_blankRetornaVacio() {
        assertThat(marcaService.buscarSimilares("   ", 5)).isEmpty();
    }

    @Test
    void buscarSimilares_delegaARepository() {
        Marca m = new Marca("Solis", true, false, false);
        ReflectionTestUtils.setField(m, "id", 1L);
        when(marcaRepository.findSimilares("soli", 8)).thenReturn(List.of(m));

        List<MarcaDTO> resultados = marcaService.buscarSimilares("soli", null);

        assertThat(resultados).hasSize(1);
        assertThat(resultados.get(0).nombre()).isEqualTo("Solis");
    }

    @Test
    void actualizar_renombraCorrectamente() {
        Marca existente = new Marca("Soliz", true, false, false);
        ReflectionTestUtils.setField(existente, "id", 2L);
        when(marcaRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(existente));
        when(marcaRepository.findByClaveNormalizada("Solis")).thenReturn(Optional.empty());
        when(marcaRepository.saveAndFlush(any(Marca.class))).thenAnswer(inv -> inv.getArgument(0));

        MarcaDTO updated = marcaService.actualizar(2L, new MarcaRequest("Solis", true, false, true));

        assertThat(updated.nombre()).isEqualTo("Solis");
        assertThat(updated.aplicaSol()).isTrue();
        verify(marcaRepository).saveAndFlush(existente);
    }
}
