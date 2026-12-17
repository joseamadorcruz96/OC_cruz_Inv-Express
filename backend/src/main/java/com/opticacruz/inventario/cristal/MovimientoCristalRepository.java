package com.opticacruz.inventario.cristal;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MovimientoCristalRepository extends JpaRepository<MovimientoCristal, Long> {

    @Query("""
            SELECT m
            FROM MovimientoCristal m
            JOIN FETCH m.cristal
            ORDER BY m.creadoEn DESC
            """)
    List<MovimientoCristal> findRecientes(Pageable pageable);
}
