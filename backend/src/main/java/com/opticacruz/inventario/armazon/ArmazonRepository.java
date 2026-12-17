package com.opticacruz.inventario.armazon;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ArmazonRepository extends JpaRepository<Armazon, Long> {

    Optional<Armazon> findByIdAndActivoTrue(Long id);

    List<Armazon> findByActivoTrueOrderByActualizadoEnDesc(Pageable pageable);

    List<Armazon> findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc();

    List<Armazon> findByActualizadoEnAfterOrderByActualizadoEnAsc(Instant desde);

    @Query(value = """
            SELECT a.*
            FROM armazones a
            WHERE a.activo = TRUE
              AND (CAST(:marcaId AS BIGINT) IS NULL OR a.marca_id = CAST(:marcaId AS BIGINT))
              AND (CAST(:ubicacion AS VARCHAR) IS NULL OR a.ubicacion = CAST(:ubicacion AS VARCHAR))
              AND (
                CAST(:tiposCsv AS TEXT) IS NULL
                OR a.tipo_armazon = ANY(string_to_array(CAST(:tiposCsv AS TEXT), ','))
              )
              AND (
                CAST(:materialesCsv AS TEXT) IS NULL
                OR a.material_armazon = ANY(string_to_array(CAST(:materialesCsv AS TEXT), ','))
              )
            ORDER BY a.codigo_modelo ASC, a.variante ASC, a.ubicacion ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Armazon> listarFiltrados(
            @Param("marcaId") Long marcaId,
            @Param("ubicacion") String ubicacion,
            @Param("tiposCsv") String tiposCsv,
            @Param("materialesCsv") String materialesCsv,
            @Param("limit") int limit
    );

    @Query(value = """
            SELECT a.*
            FROM armazones a
            WHERE a.activo = TRUE
              AND (CAST(:marcaId AS BIGINT) IS NULL OR a.marca_id = CAST(:marcaId AS BIGINT))
              AND (CAST(:ubicacion AS VARCHAR) IS NULL OR a.ubicacion = CAST(:ubicacion AS VARCHAR))
              AND (
                CAST(:tiposCsv AS TEXT) IS NULL
                OR a.tipo_armazon = ANY(string_to_array(CAST(:tiposCsv AS TEXT), ','))
              )
              AND (
                CAST(:materialesCsv AS TEXT) IS NULL
                OR a.material_armazon = ANY(string_to_array(CAST(:materialesCsv AS TEXT), ','))
              )
              AND (
                a.texto_busqueda LIKE '%' || lower(f_unaccent(:q)) || '%'
                OR word_similarity(lower(f_unaccent(:q)), a.texto_busqueda) >= 0.30
                OR similarity(lower(f_unaccent(:q)), a.texto_busqueda) >= 0.22
              )
            ORDER BY
              CASE
                WHEN lower(f_unaccent(a.codigo_modelo)) = lower(f_unaccent(:q)) THEN 0
                WHEN lower(f_unaccent(a.codigo_modelo)) LIKE lower(f_unaccent(:q)) || '%' THEN 1
                WHEN a.texto_busqueda LIKE '%' || lower(f_unaccent(:q)) || '%' THEN 2
                ELSE 3
              END,
              GREATEST(
                word_similarity(lower(f_unaccent(:q)), a.texto_busqueda),
                similarity(lower(f_unaccent(:q)), a.texto_busqueda)
              ) DESC,
              a.actualizado_en DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Armazon> buscarPredictivo(
            @Param("q") String query,
            @Param("marcaId") Long marcaId,
            @Param("ubicacion") String ubicacion,
            @Param("tiposCsv") String tiposCsv,
            @Param("materialesCsv") String materialesCsv,
            @Param("limit") int limit
    );

    @Query(value = """
            SELECT EXISTS(
                SELECT 1
                FROM armazones a
                WHERE a.activo = TRUE
                  AND a.marca_id = :marcaId
                  AND lower(f_unaccent(a.codigo_modelo)) = lower(f_unaccent(:codigoModelo))
                  AND lower(f_unaccent(a.variante)) = lower(f_unaccent(:variante))
                  AND a.ubicacion = :ubicacion
                  AND (CAST(:excludeId AS BIGINT) IS NULL OR a.id <> CAST(:excludeId AS BIGINT))
            )
            """, nativeQuery = true)
    boolean existsActivoByIdentidad(
            @Param("marcaId") Long marcaId,
            @Param("codigoModelo") String codigoModelo,
            @Param("variante") String variante,
            @Param("ubicacion") String ubicacion,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE armazones
            SET stock = stock + :delta,
                version = version + 1,
                actualizado_en = NOW()
            WHERE id = :id
              AND activo = TRUE
              AND (stock + :delta) >= 0
            """, nativeQuery = true)
    int ajustarStockAtomico(@Param("id") Long id, @Param("delta") int delta);
}
