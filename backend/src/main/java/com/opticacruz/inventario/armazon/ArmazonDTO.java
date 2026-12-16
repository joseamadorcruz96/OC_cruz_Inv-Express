package com.opticacruz.inventario.armazon;

import java.time.Instant;

public record ArmazonDTO(
        Long id,
        String marca,
        String codigoModelo,
        String variante,
        long precio,
        int stock,
        String proveedor,
        boolean activo,
        int version,
        Instant actualizadoEn
) {
    public static ArmazonDTO fromEntity(Armazon a) {
        return new ArmazonDTO(
                a.getId(),
                a.getMarca(),
                a.getCodigoModelo(),
                a.getVariante(),
                a.getPrecioClp(),
                a.getStock(),
                a.getProveedor(),
                Boolean.TRUE.equals(a.getActivo()),
                a.getVersion() != null ? a.getVersion() : 0,
                a.getActualizadoEn()
        );
    }
}
