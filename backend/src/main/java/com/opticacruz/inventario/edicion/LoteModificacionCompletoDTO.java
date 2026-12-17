package com.opticacruz.inventario.edicion;

import java.util.List;

public record LoteModificacionCompletoDTO(
        LoteModificacionDTO lote,
        List<LoteModificacionDetalleDTO> detalles
) {}
