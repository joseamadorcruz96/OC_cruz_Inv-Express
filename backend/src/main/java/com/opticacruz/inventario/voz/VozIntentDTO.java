package com.opticacruz.inventario.voz;

public record VozIntentDTO(
        AccionVoz accion,
        String marca,
        String codigoModelo,
        String variante,
        Long precio,
        Integer cantidad,
        String proveedor
) {
    public int cantidadEfectiva() {
        return (cantidad != null && cantidad > 0) ? cantidad : 1;
    }
}
