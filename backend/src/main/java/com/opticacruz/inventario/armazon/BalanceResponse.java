package com.opticacruz.inventario.armazon;

import java.time.Instant;
import java.util.List;

public record BalanceResponse(
        Instant generadoEn,
        int totalModelos,
        int totalUnidades,
        long valorizacionTotalClp,
        long valorizacionCostoTotalClp,
        int sinStockCount,
        int stockBajoCount,
        List<BalanceItemDTO> items
) {}
