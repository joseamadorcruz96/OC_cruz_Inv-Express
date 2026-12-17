package com.opticacruz.inventario.edicion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoteModificacionDetalleRepository extends JpaRepository<LoteModificacionDetalle, Long> {

    List<LoteModificacionDetalle> findByLoteIdOrderByIdAsc(Long loteId);
}
