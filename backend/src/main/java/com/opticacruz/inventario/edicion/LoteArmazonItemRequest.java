package com.opticacruz.inventario.edicion;

import com.opticacruz.inventario.armazon.MaterialArmazon;
import com.opticacruz.inventario.armazon.TipoArmazon;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record LoteArmazonItemRequest(
        @NotNull(message = "El id de armazón es obligatorio")
        Long armazonId,

        @NotNull(message = "El delta de stock es obligatorio")
        Integer deltaStock,

        @Min(value = 0, message = "El precio debe ser >= 0")
        Long nuevoPrecio,

        @Min(value = 0, message = "El costo debe ser >= 0")
        Long nuevoCosto,

        TipoArmazon nuevoTipo,

        MaterialArmazon nuevoMaterial
) {}
