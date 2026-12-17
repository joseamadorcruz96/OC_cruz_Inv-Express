package com.opticacruz.inventario.cristal;

import java.time.Instant;
import java.util.List;

public record BalanceCristalesResponse(
        Instant generadoEn,
        int totalSkus,
        int totalUnidades,
        long valorizacionCostoTotalClp,
        long valorizacionVentaTotalClp,
        int sinStockCount,
        int stockBajoCount,
        List<BalanceCristalFamiliaDTO> familias
) {}
