package com.opticacruz.inventario.armazon;

import jakarta.validation.constraints.Size;

public record AjusteStockRequest(
        Integer delta,
        OrigenMovimiento origen,
        @Size(max = 200, message = "La nota no puede superar 200 caracteres")
        String nota
) {}
