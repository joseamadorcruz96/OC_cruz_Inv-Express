package com.opticacruz.inventario.armazon;

public record BalanceItemDTO(
        Long id,
        String marca,
        String codigoModelo,
        String variante,
        long precio,
        int stock,
        long subtotalClp,
        String proveedor
) {}
