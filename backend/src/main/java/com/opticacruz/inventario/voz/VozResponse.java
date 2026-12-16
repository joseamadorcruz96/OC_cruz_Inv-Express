package com.opticacruz.inventario.voz;

import com.opticacruz.inventario.armazon.ArmazonDTO;

import java.util.List;

public record VozResponse(
        boolean ejecutado,
        boolean requiereConfirmacion,
        AccionVoz accion,
        String mensajeConfirmacion,
        VozIntentDTO datosExtraidos,
        ArmazonDTO armazon,
        List<ArmazonDTO> candidatos
) {}
