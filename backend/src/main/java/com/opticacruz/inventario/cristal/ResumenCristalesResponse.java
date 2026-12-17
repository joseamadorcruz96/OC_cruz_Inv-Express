package com.opticacruz.inventario.cristal;

import java.time.Instant;
import java.util.List;

public record ResumenCristalesResponse(
        Instant generadoEn,
        int totalSkus,
        int totalUnidades,
        long valorizacionCostoTotalClp,
        long valorizacionVentaTotalClp,
        List<ResumenMaterialCristalDTO> materiales
) {}
