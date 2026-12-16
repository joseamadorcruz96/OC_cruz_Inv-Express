package com.opticacruz.inventario.auth;

public record CurrentUserResponse(
        String usuario,
        String rol
) {}
