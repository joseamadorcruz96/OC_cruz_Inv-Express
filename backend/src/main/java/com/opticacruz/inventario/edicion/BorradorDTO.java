package com.opticacruz.inventario.edicion;

import java.time.Instant;
import java.util.Map;

public record BorradorDTO(
        Long id,
        String usuario,
        AmbitoEdicion ambito,
        Map<String, Object> filtros,
        Map<String, Object> cambios,
        Instant actualizadoEn
) {
    public static BorradorDTO fromEntity(BorradorEdicion b) {
        return new BorradorDTO(
                b.getId(),
                b.getUsuario(),
                b.getAmbito(),
                b.getFiltrosJson(),
                b.getCambiosJson(),
                b.getActualizadoEn()
        );
    }
}
