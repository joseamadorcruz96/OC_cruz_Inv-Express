package com.opticacruz.inventario.armazon;

import java.time.Instant;

public record MovimientoStockDTO(
        Long id,
        Long armazonId,
        String marca,
        String codigoModelo,
        String variante,
        String usuario,
        int delta,
        int stockResultante,
        OrigenMovimiento origen,
        String nota,
        Instant creadoEn
) {
    public static MovimientoStockDTO fromEntity(MovimientoStock m) {
        Armazon a = m.getArmazon();
        return new MovimientoStockDTO(
                m.getId(),
                a.getId(),
                a.getMarca(),
                a.getCodigoModelo(),
                a.getVariante(),
                m.getUsuario(),
                m.getDelta(),
                m.getStockResultante(),
                m.getOrigen(),
                m.getNota(),
                m.getCreadoEn()
        );
    }
}
