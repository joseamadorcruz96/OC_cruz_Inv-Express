package com.opticacruz.inventario.edicion;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record LoteCristalItemRequest(
        Long cristalId,

        @NotNull(message = "La esfera es obligatoria")
        @DecimalMin(value = "-20.00")
        @DecimalMax(value = "20.00")
        BigDecimal esfera,

        @NotNull(message = "El cilindro es obligatorio")
        @DecimalMin(value = "-10.00")
        @DecimalMax(value = "10.00")
        BigDecimal cilindro,

        @NotNull(message = "El delta de stock es obligatorio")
        Integer deltaStock,

        @Min(value = 0, message = "El precio unitario debe ser >= 0")
        Long nuevoPrecioVenta,

        @Min(value = 0, message = "El costo debe ser >= 0")
        Long nuevoCosto
) {}
