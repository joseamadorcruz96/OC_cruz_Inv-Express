package com.opticacruz.inventario.cristal;

import java.util.List;

public record ResumenMaterialCristalDTO(
        MaterialCristal material,
        String materialEtiqueta,
        int totalSkus,
        int totalUnidades,
        long valorizacionCostoClp,
        long valorizacionVentaClp,
        List<ResumenSubgrupoCristalDTO> subgrupos
) {}
