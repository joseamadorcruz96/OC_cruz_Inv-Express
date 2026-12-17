package com.opticacruz.inventario.armazon;

public record BalanceItemDTO(
        Long id,
        Long marcaId,
        String marca,
        String codigoModelo,
        String variante,
        UbicacionArmazon ubicacion,
        long precio,
        long costo,
        int stock,
        long subtotalClp,
        long subtotalCostoClp,
        String proveedor
) {}
