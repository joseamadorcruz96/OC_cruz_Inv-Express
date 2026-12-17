package com.opticacruz.inventario.cristal;

import java.util.List;

public record BalanceCristalFamiliaDTO(
        String familiaEtiqueta,
        TipoOptico tipoOptico,
        MaterialCristal material,
        BaseOptica baseOptica,
        List<String> tratamientos,
        int skus,
        int unidades,
        long valorizacionCostoClp,
        long valorizacionVentaClp
) {}
