package com.opticacruz.inventario.armazon;

import java.time.Instant;

public record ArmazonDTO(
        Long id,
        Long marcaId,
        String marca,
        String codigoModelo,
        String variante,
        long precio,
        long costo,
        int stock,
        UbicacionArmazon ubicacion,
        TipoArmazon tipoArmazon,
        MaterialArmazon materialArmazon,
        String proveedor,
        boolean activo,
        int version,
        Instant actualizadoEn
) {
    public static ArmazonDTO fromEntity(Armazon a) {
        return new ArmazonDTO(
                a.getId(),
                a.getMarcaId(),
                a.getMarca(),
                a.getCodigoModelo(),
                a.getVariante(),
                a.getPrecioClp(),
                a.getCostoClp(),
                a.getStock(),
                a.getUbicacion(),
                a.getTipoArmazon(),
                a.getMaterialArmazon(),
                a.getProveedor(),
                Boolean.TRUE.equals(a.getActivo()),
                a.getVersion() != null ? a.getVersion() : 0,
                a.getActualizadoEn()
        );
    }
}
