package com.opticacruz.inventario.edicion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record LoteArmazonesRequest(
        Map<String, Object> filtrosAplicados,

        @Size(max = 250)
        String nota,

        @NotEmpty(message = "Debe haber al menos un cambio para guardar")
        @Valid
        List<LoteArmazonItemRequest> items
) {}
