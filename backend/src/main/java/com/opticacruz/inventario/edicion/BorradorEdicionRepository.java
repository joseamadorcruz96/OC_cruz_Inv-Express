package com.opticacruz.inventario.edicion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BorradorEdicionRepository extends JpaRepository<BorradorEdicion, Long> {

    Optional<BorradorEdicion> findByUsuarioAndAmbito(String usuario, AmbitoEdicion ambito);

    void deleteByUsuarioAndAmbito(String usuario, AmbitoEdicion ambito);
}
