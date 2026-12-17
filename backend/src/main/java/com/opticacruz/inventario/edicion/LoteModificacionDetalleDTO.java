package com.opticacruz.inventario.edicion;

import java.util.Map;

public record LoteModificacionDetalleDTO(
        Long id,
        Long entidadId,
        String etiqueta,
        Map<String, Object> estadoAnterior,
        Map<String, Object> estadoPosterior,
        int deltaStock,
        int stockAnterior,
        int stockResultante
) {
    public static LoteModificacionDetalleDTO fromEntity(LoteModificacionDetalle d) {
        return new LoteModificacionDetalleDTO(
                d.getId(),
                d.getEntidadId(),
                d.getEtiqueta(),
                d.getEstadoAnterior(),
                d.getEstadoPosterior(),
                d.getDeltaStock(),
                d.getStockAnterior(),
                d.getStockResultante()
        );
    }
}
