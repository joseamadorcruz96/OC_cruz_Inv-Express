package com.opticacruz.inventario.cristal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CristalRequest(
        Long marcaId,

        @NotNull(message = "El material es obligatorio")
        MaterialCristal material,

        @DecimalMin(value = "1.45", message = "El índice debe ser mayor o igual a 1.45")
        @DecimalMax(value = "1.95", message = "El índice debe ser menor o igual a 1.95")
        BigDecimal indice,

        BaseOptica baseOptica,

        List<String> tratamientos,

        @NotNull(message = "La esfera es obligatoria")
        @DecimalMin(value = "-20.00", message = "La esfera debe estar entre -20.00 y +20.00")
        @DecimalMax(value = "20.00", message = "La esfera debe estar entre -20.00 y +20.00")
        BigDecimal esfera,

        @DecimalMin(value = "-10.00", message = "El cilindro debe estar entre -10.00 y +10.00")
        @DecimalMax(value = "10.00", message = "El cilindro debe estar entre -10.00 y +10.00")
        BigDecimal cilindro,

        @Min(value = 50, message = "El diámetro debe estar entre 50 y 85 mm")
        @Max(value = 85, message = "El diámetro debe estar entre 50 y 85 mm")
        Short diametro,

        @Size(max = 80, message = "El nombre de producto no puede superar 80 caracteres")
        String nombreProducto,

        @Min(value = 0, message = "El costo debe ser mayor o igual a 0")
        Long costo,

        @Min(value = 0, message = "El precio de venta debe ser mayor o igual a 0")
        Long precioVenta,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        Integer version
) {}
