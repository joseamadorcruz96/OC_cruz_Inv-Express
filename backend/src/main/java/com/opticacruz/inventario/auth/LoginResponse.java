package com.opticacruz.inventario.auth;

import java.time.Instant;

public record LoginResponse(
        String token,
        String tipo,
        String usuario,
        String rol,
        Instant expiraEn
) {}
