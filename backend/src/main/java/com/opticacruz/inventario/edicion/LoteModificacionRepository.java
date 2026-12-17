package com.opticacruz.inventario.edicion;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoteModificacionRepository extends JpaRepository<LoteModificacion, Long> {

    List<LoteModificacion> findAllByOrderByCreadoEnDesc(Pageable pageable);

    List<LoteModificacion> findByAmbitoOrderByCreadoEnDesc(AmbitoEdicion ambito, Pageable pageable);
}
