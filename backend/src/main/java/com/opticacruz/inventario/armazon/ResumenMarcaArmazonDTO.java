package com.opticacruz.inventario.armazon;

public record ResumenMarcaArmazonDTO(
        Long marcaId,
        String marca,
        int totalModelos,
        int totalUnidades,
        int unidadesSala,
        int unidadesBodega,
        int modelosOpticos,
        int modelosSol,
        long valorizacionCostoClp,
        long valorizacionVentaClp
) {}
