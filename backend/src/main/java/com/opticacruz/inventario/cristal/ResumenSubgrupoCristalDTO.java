package com.opticacruz.inventario.cristal;

import java.util.List;

public record ResumenSubgrupoCristalDTO(
        String etiqueta,
        BaseOptica baseOptica,
        List<String> tratamientos,
        int skus,
        int unidades,
        long valorizacionCostoClp,
        long valorizacionVentaClp
) {}
