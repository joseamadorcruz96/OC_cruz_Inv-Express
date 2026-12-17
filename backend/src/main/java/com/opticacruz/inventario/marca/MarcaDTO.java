package com.opticacruz.inventario.marca;

public record MarcaDTO(
        Long id,
        String nombre,
        boolean aplicaArmazones,
        boolean aplicaCristales,
        boolean aplicaSol,
        boolean activo
) {
    public static MarcaDTO fromEntity(Marca m) {
        return new MarcaDTO(
                m.getId(),
                m.getNombre(),
                Boolean.TRUE.equals(m.getAplicaArmazones()),
                Boolean.TRUE.equals(m.getAplicaCristales()),
                Boolean.TRUE.equals(m.getAplicaSol()),
                Boolean.TRUE.equals(m.getActivo())
        );
    }
}
