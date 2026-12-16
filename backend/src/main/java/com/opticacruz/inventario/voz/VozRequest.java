package com.opticacruz.inventario.voz;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VozRequest(
        @NotBlank(message = "El texto dictado es obligatorio")
        @Size(min = 2, max = 300, message = "El texto dictado debe tener entre 2 y 300 caracteres")
        String texto
) {}
