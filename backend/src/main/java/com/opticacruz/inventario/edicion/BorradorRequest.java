package com.opticacruz.inventario.edicion;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record BorradorRequest(
        @NotNull(message = "El ámbito del borrador es obligatorio")
        AmbitoEdicion ambito,
        Map<String, Object> filtros,
        Map<String, Object> cambios
) {}
