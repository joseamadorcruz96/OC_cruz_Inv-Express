package com.opticacruz.inventario.armazon;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ArmazonRequest(
        @NotBlank(message = "La marca es obligatoria")
        @Size(max = 80, message = "La marca no puede superar 80 caracteres")
        String marca,

        @NotBlank(message = "El código de modelo es obligatorio")
        @Size(max = 80, message = "El código de modelo no puede superar 80 caracteres")
        String codigoModelo,

        @Size(max = 120, message = "La variante no puede superar 120 caracteres")
        String variante,

        @NotNull(message = "El precio es obligatorio")
        @Min(value = 0, message = "El precio debe ser mayor o igual a 0")
        Long precio,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        @Size(max = 80, message = "El proveedor no puede superar 80 caracteres")
        String proveedor,

        Integer version
) {}
