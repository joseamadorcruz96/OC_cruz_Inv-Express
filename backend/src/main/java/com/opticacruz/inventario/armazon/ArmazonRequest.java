package com.opticacruz.inventario.armazon;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ArmazonRequest(
        Long marcaId,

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

        @Min(value = 0, message = "El costo debe ser mayor o igual a 0")
        Long costo,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        UbicacionArmazon ubicacion,

        TipoArmazon tipoArmazon,

        MaterialArmazon materialArmazon,

        @Size(max = 80, message = "El proveedor no puede superar 80 caracteres")
        String proveedor,

        Integer version
) {
    @AssertTrue(message = "Debes seleccionar o indicar una marca")
    public boolean isMarcaValida() {
        return marcaId != null || (marca != null && !marca.isBlank());
    }
}
