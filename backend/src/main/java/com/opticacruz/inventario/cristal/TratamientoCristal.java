package com.opticacruz.inventario.cristal;

import java.util.Arrays;
import java.util.Locale;

public enum TratamientoCristal {
    AR,
    FILTRO_AZUL,
    POLARIZADO,
    UV,
    HIDROFOBICO,
    ESPEJADO;

    public static TratamientoCristal fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return Arrays.stream(values())
                .filter(t -> t.name().equals(normalized))
                .findFirst()
                .orElse(null);
    }
}
