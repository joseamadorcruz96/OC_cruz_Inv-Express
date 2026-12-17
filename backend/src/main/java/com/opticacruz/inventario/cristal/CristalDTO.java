package com.opticacruz.inventario.cristal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CristalDTO(
        Long id,
        Long marcaId,
        String marcaNombre,
        MaterialCristal material,
        BigDecimal indice,
        BaseOptica baseOptica,
        List<String> tratamientos,
        BigDecimal esfera,
        BigDecimal cilindro,
        TipoOptico tipoOptico,
        Short diametro,
        String nombreProducto,
        long costo,
        Long precioVenta,
        int stock,
        boolean activo,
        int version,
        Instant actualizadoEn,
        boolean coincidenciaTranspuesta
) {
    public static CristalDTO fromEntity(Cristal c, String marcaNombre, boolean coincidenciaTranspuesta) {
        return new CristalDTO(
                c.getId(),
                c.getMarcaId(),
                marcaNombre,
                c.getMaterial(),
                c.getIndice(),
                c.getBaseOptica(),
                c.getTratamientosList(),
                c.getEsfera(),
                c.getCilindro(),
                c.getTipoOpticoEfectivo(),
                c.getDiametro(),
                c.getNombreProducto(),
                c.getCostoClp(),
                c.getPrecioVentaClp(),
                c.getStock(),
                Boolean.TRUE.equals(c.getActivo()),
                c.getVersion() != null ? c.getVersion() : 0,
                c.getActualizadoEn(),
                coincidenciaTranspuesta
        );
    }

    public static CristalDTO fromEntity(Cristal c, String marcaNombre) {
        return fromEntity(c, marcaNombre, false);
    }
}
