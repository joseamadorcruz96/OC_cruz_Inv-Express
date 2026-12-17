package com.opticacruz.inventario.marca;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MarcaRepository extends JpaRepository<Marca, Long> {

    List<Marca> findByActivoTrueOrderByNombreAsc();

    List<Marca> findByActivoTrueAndAplicaArmazonesTrueOrderByNombreAsc();

    List<Marca> findByActivoTrueAndAplicaCristalesTrueOrderByNombreAsc();

    List<Marca> findByActivoTrueAndAplicaSolTrueOrderByNombreAsc();

    Optional<Marca> findByIdAndActivoTrue(Long id);

    @Query(value = """
            SELECT m.*
            FROM marcas m
            WHERE m.clave_normalizada = f_marca_clave(:nombre)
            LIMIT 1
            """, nativeQuery = true)
    Optional<Marca> findByClaveNormalizada(@Param("nombre") String nombre);

    @Query(value = """
            SELECT m.*
            FROM marcas m
            WHERE m.activo = TRUE
              AND (
                lower(f_unaccent(m.nombre)) LIKE '%' || lower(f_unaccent(:q)) || '%'
                OR similarity(lower(f_unaccent(m.nombre)), lower(f_unaccent(:q))) >= 0.35
              )
            ORDER BY
              similarity(lower(f_unaccent(m.nombre)), lower(f_unaccent(:q))) DESC,
              m.nombre ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Marca> findSimilares(@Param("q") String query, @Param("limit") int limit);
}
