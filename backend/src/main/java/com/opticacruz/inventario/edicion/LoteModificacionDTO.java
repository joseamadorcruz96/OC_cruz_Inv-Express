package com.opticacruz.inventario.edicion;

import java.time.Instant;
import java.util.Map;

public record LoteModificacionDTO(
        Long id,
        AmbitoEdicion ambito,
        String usuario,
        Map<String, Object> filtrosAplicados,
        int totalItemsModificados,
        int deltaNeto,
        boolean revertido,
        Instant revertidoEn,
        String revertidoPor,
        String nota,
        Instant creadoEn
) {
    public static LoteModificacionDTO fromEntity(LoteModificacion l) {
        return new LoteModificacionDTO(
                l.getId(),
                l.getAmbito(),
                l.getUsuario(),
                l.getFiltrosAplicados(),
                l.getTotalItemsModificados(),
                l.getDeltaNeto(),
                Boolean.TRUE.equals(l.getRevertido()),
                l.getRevertidoEn(),
                l.getRevertidoPor(),
                l.getNota(),
                l.getCreadoEn()
        );
    }
}
