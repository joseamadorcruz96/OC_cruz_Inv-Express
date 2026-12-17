package com.opticacruz.inventario.marca;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MarcaRequest(
        @NotBlank(message = "El nombre de la marca es obligatorio")
        @Size(max = 80, message = "El nombre de la marca no puede superar 80 caracteres")
        String nombre,
        Boolean aplicaArmazones,
        Boolean aplicaCristales,
        Boolean aplicaSol
) {}
