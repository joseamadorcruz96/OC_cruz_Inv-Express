package com.opticacruz.inventario.armazon;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MovimientoStockRepository extends JpaRepository<MovimientoStock, Long> {

    @Query("""
            SELECT m
            FROM MovimientoStock m
            JOIN FETCH m.armazon
            ORDER BY m.creadoEn DESC
            """)
    List<MovimientoStock> findRecientes(Pageable pageable);
}
