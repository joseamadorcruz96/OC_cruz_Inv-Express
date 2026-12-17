package com.opticacruz.inventario.edicion;

import com.opticacruz.inventario.cristal.BaseOptica;
import com.opticacruz.inventario.cristal.MaterialCristal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record LoteCristalesRequest(
        @NotNull(message = "El material es obligatorio")
        MaterialCristal material,

        BaseOptica baseOptica,

        List<String> tratamientos,

        @DecimalMin(value = "1.45")
        @DecimalMax(value = "1.95")
        BigDecimal indice,

        Map<String, Object> filtrosAplicados,

        @Size(max = 250)
        String nota,

        @NotEmpty(message = "Debe haber al menos un cambio para guardar")
        @Valid
        List<LoteCristalItemRequest> items
) {}
