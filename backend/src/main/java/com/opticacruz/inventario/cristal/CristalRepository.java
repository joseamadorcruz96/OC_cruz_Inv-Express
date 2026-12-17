package com.opticacruz.inventario.cristal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CristalRepository extends JpaRepository<Cristal, Long> {

    Optional<Cristal> findByIdAndActivoTrue(Long id);

    List<Cristal> findByActivoTrueOrderByMaterialAscBaseOpticaAscEsferaAscCilindroAsc();

    @Query(value = """
            SELECT c.*
            FROM cristales c
            WHERE c.activo = TRUE
              AND c.material = :material
              AND c.base_optica = :baseOptica
              AND c.tratamientos = COALESCE(string_to_array(NULLIF(CAST(:tratamientosCsv AS TEXT), ''), ','), ARRAY[]::TEXT[])
              AND (
                (:sinIndice = TRUE AND c.indice IS NULL)
                OR (:sinIndice = FALSE AND (CAST(:indice AS NUMERIC) IS NULL OR c.indice = CAST(:indice AS NUMERIC)))
              )
            ORDER BY c.cilindro DESC, ABS(c.esfera) ASC, c.esfera ASC, c.id ASC
            """, nativeQuery = true)
    List<Cristal> buscarMatrizExacta(
            @Param("material") String material,
            @Param("baseOptica") String baseOptica,
            @Param("tratamientosCsv") String tratamientosCsv,
            @Param("indice") BigDecimal indice,
            @Param("sinIndice") boolean sinIndice
    );

    @Query(value = """
            SELECT c.*
            FROM cristales c
            LEFT JOIN marcas m ON m.id = c.marca_id
            WHERE c.activo = TRUE
              AND (
                (CAST(:esfera AS NUMERIC) IS NULL AND CAST(:cilindro AS NUMERIC) IS NULL)
                OR (
                  CAST(:esferaTransp AS NUMERIC) IS NOT NULL
                  AND (
                    (c.esfera = CAST(:esfera AS NUMERIC) AND c.cilindro = CAST(:cilindro AS NUMERIC))
                    OR (c.esfera = CAST(:esferaTransp AS NUMERIC) AND c.cilindro = CAST(:cilindroTransp AS NUMERIC))
                  )
                )
                OR (
                  CAST(:esferaTransp AS NUMERIC) IS NULL
                  AND (CAST(:esfera AS NUMERIC) IS NULL OR c.esfera = CAST(:esfera AS NUMERIC))
                  AND (CAST(:cilindro AS NUMERIC) IS NULL OR c.cilindro = CAST(:cilindro AS NUMERIC))
                )
              )
              AND (CAST(:material AS VARCHAR) IS NULL OR c.material = CAST(:material AS VARCHAR))
              AND (CAST(:baseOptica AS VARCHAR) IS NULL OR c.base_optica = CAST(:baseOptica AS VARCHAR))
              AND (CAST(:tipoOptico AS VARCHAR) IS NULL OR c.tipo_optico = CAST(:tipoOptico AS VARCHAR))
              AND (CAST(:indice AS NUMERIC) IS NULL OR c.indice = CAST(:indice AS NUMERIC))
              AND (CAST(:marcaId AS BIGINT) IS NULL OR c.marca_id = CAST(:marcaId AS BIGINT))
              AND (
                CAST(:tratamientosCsv AS TEXT) IS NULL
                OR c.tratamientos @> string_to_array(CAST(:tratamientosCsv AS TEXT), ',')
              )
              AND (:soloConStock = FALSE OR c.stock > 0)
              AND (
                CAST(:q AS TEXT) IS NULL
                OR lower(f_unaccent(c.nombre_producto)) LIKE '%' || lower(f_unaccent(CAST(:q AS TEXT))) || '%'
                OR (m.nombre IS NOT NULL AND lower(f_unaccent(m.nombre)) LIKE '%' || lower(f_unaccent(CAST(:q AS TEXT))) || '%')
              )
            ORDER BY
              CASE
                WHEN CAST(:esfera AS NUMERIC) IS NOT NULL AND CAST(:cilindro AS NUMERIC) IS NOT NULL
                  AND c.esfera = CAST(:esfera AS NUMERIC) AND c.cilindro = CAST(:cilindro AS NUMERIC)
                THEN 0
                ELSE 1
              END,
              CASE WHEN c.stock > 0 THEN 0 ELSE 1 END,
              c.actualizado_en DESC,
              c.esfera ASC,
              c.cilindro ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Cristal> buscarPorReceta(
            @Param("esfera") BigDecimal esfera,
            @Param("cilindro") BigDecimal cilindro,
            @Param("esferaTransp") BigDecimal esferaTransp,
            @Param("cilindroTransp") BigDecimal cilindroTransp,
            @Param("material") String material,
            @Param("baseOptica") String baseOptica,
            @Param("tipoOptico") String tipoOptico,
            @Param("indice") BigDecimal indice,
            @Param("marcaId") Long marcaId,
            @Param("tratamientosCsv") String tratamientosCsv,
            @Param("soloConStock") boolean soloConStock,
            @Param("q") String q,
            @Param("limit") int limit
    );

    @Query(value = """
            SELECT EXISTS(
                SELECT 1
                FROM cristales c
                WHERE c.activo = TRUE
                  AND c.material = :material
                  AND coalesce(c.indice, 0) = coalesce(CAST(:indice AS NUMERIC), 0)
                  AND c.base_optica = :baseOptica
                  AND c.tratamientos = COALESCE(string_to_array(NULLIF(CAST(:tratamientosCsv AS TEXT), ''), ','), ARRAY[]::TEXT[])
                  AND c.esfera = :esfera
                  AND c.cilindro = :cilindro
                  AND coalesce(c.diametro, 0) = coalesce(CAST(:diametro AS SMALLINT), 0)
                  AND coalesce(c.marca_id, 0) = coalesce(CAST(:marcaId AS BIGINT), 0)
                  AND lower(f_unaccent(c.nombre_producto)) = lower(f_unaccent(:nombreProducto))
                  AND (CAST(:excludeId AS BIGINT) IS NULL OR c.id <> CAST(:excludeId AS BIGINT))
            )
            """, nativeQuery = true)
    boolean existsActivoBySku(
            @Param("material") String material,
            @Param("indice") BigDecimal indice,
            @Param("baseOptica") String baseOptica,
            @Param("tratamientosCsv") String tratamientosCsv,
            @Param("esfera") BigDecimal esfera,
            @Param("cilindro") BigDecimal cilindro,
            @Param("diametro") Short diametro,
            @Param("marcaId") Long marcaId,
            @Param("nombreProducto") String nombreProducto,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE cristales
            SET stock = stock + :delta,
                version = version + 1,
                actualizado_en = NOW()
            WHERE id = :id
              AND activo = TRUE
              AND (stock + :delta) >= 0
            """, nativeQuery = true)
    int ajustarStockAtomico(@Param("id") Long id, @Param("delta") int delta);
}
