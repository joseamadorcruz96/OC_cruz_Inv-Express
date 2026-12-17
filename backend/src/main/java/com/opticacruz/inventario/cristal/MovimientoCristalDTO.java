package com.opticacruz.inventario.cristal;

import com.opticacruz.inventario.armazon.OrigenMovimiento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record MovimientoCristalDTO(
        Long id,
        Long cristalId,
        MaterialCristal material,
        BigDecimal indice,
        BaseOptica baseOptica,
        List<String> tratamientos,
        BigDecimal esfera,
        BigDecimal cilindro,
        String nombreProducto,
        String usuario,
        int delta,
        int stockResultante,
        OrigenMovimiento origen,
        String nota,
        Instant creadoEn
) {
    public static MovimientoCristalDTO fromEntity(MovimientoCristal m) {
        Cristal c = m.getCristal();
        return new MovimientoCristalDTO(
                m.getId(),
                c.getId(),
                c.getMaterial(),
                c.getIndice(),
                c.getBaseOptica(),
                c.getTratamientosList(),
                c.getEsfera(),
                c.getCilindro(),
                c.getNombreProducto(),
                m.getUsuario(),
                m.getDelta(),
                m.getStockResultante(),
                m.getOrigen(),
                m.getNota(),
                m.getCreadoEn()
        );
    }
}
