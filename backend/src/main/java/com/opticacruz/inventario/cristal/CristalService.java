package com.opticacruz.inventario.cristal;

import com.opticacruz.inventario.armazon.OrigenMovimiento;
import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.marca.Marca;
import com.opticacruz.inventario.marca.MarcaRepository;
import com.opticacruz.inventario.marca.MarcaService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class CristalService {

    private static final int DEFAULT_SEARCH_LIMIT = 40;
    private static final int MAX_SEARCH_LIMIT = 100;
    private static final int MAX_MOVIMIENTOS_LIMIT = 100;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal QUARTER_STEP_CENTS = BigDecimal.valueOf(25);

    private final CristalRepository cristalRepository;
    private final MovimientoCristalRepository movimientoCristalRepository;
    private final MarcaService marcaService;
    private final MarcaRepository marcaRepository;
    private final AppProperties appProperties;

    public CristalService(
            CristalRepository cristalRepository,
            MovimientoCristalRepository movimientoCristalRepository,
            MarcaService marcaService,
            MarcaRepository marcaRepository,
            AppProperties appProperties
    ) {
        this.cristalRepository = cristalRepository;
        this.movimientoCristalRepository = movimientoCristalRepository;
        this.marcaService = marcaService;
        this.marcaRepository = marcaRepository;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<CristalDTO> buscar(
            BigDecimal esferaParam,
            BigDecimal cilindroParam,
            boolean incluirTransposicion,
            MaterialCristal material,
            BaseOptica baseOptica,
            TipoOptico tipoOptico,
            BigDecimal indiceParam,
            Long marcaId,
            List<String> tratamientosParam,
            boolean soloConStock,
            String query,
            Integer limitParam
    ) {
        BigDecimal esfera = normalizeOptionalDiopter(esferaParam, "esfera", -20, 20);
        BigDecimal cilindro = normalizeOptionalDiopter(cilindroParam, "cilindro", -10, 10);
        BigDecimal indice = indiceParam != null ? indiceParam.setScale(2, RoundingMode.HALF_UP) : null;

        BigDecimal esferaTransp = null;
        BigDecimal cilindroTransp = null;
        if (incluirTransposicion
                && esfera != null
                && cilindro != null
                && cilindro.compareTo(BigDecimal.ZERO) != 0) {
            esferaTransp = esfera.add(cilindro).setScale(2, RoundingMode.HALF_UP);
            cilindroTransp = cilindro.negate().setScale(2, RoundingMode.HALF_UP);
        }

        List<String> tratsNormalizados = normalizeTratamientos(tratamientosParam);
        String tratamientosCsv = tratsNormalizados.isEmpty() ? null : String.join(",", tratsNormalizados);
        String q = normalizeOptional(query);
        int limit = normalizeLimit(limitParam, DEFAULT_SEARCH_LIMIT, MAX_SEARCH_LIMIT);

        List<Cristal> encontrados = cristalRepository.buscarPorReceta(
                esfera,
                cilindro,
                esferaTransp,
                cilindroTransp,
                material != null ? material.name() : null,
                baseOptica != null ? baseOptica.name() : null,
                tipoOptico != null ? tipoOptico.name() : null,
                indice,
                marcaId,
                tratamientosCsv,
                soloConStock,
                q,
                limit
        );

        Map<Long, String> marcasMap = resolveMarcaNames(encontrados);
        BigDecimal finalEsfTransp = esferaTransp;
        BigDecimal finalCilTransp = cilindroTransp;

        return encontrados.stream()
                .map(c -> {
                    boolean esTransposicion = finalEsfTransp != null
                            && c.getEsfera().compareTo(finalEsfTransp) == 0
                            && c.getCilindro().compareTo(finalCilTransp) == 0;
                    String marcaNombre = c.getMarcaId() != null ? marcasMap.get(c.getMarcaId()) : null;
                    return CristalDTO.fromEntity(c, marcaNombre, esTransposicion);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CristalDTO> obtenerMatrizExacta(
            MaterialCristal material,
            BaseOptica baseOpticaParam,
            List<String> tratamientosParam,
            BigDecimal indiceParam,
            boolean soloSinIndice
    ) {
        if (material == null) {
            throw ApiException.badRequest("MATERIAL_REQUERIDO", "Debes seleccionar un material.");
        }
        BaseOptica baseOptica = baseOpticaParam != null ? baseOpticaParam : BaseOptica.BLANCO;
        List<String> trats = normalizeTratamientos(tratamientosParam);
        String tratamientosCsv = String.join(",", trats);
        BigDecimal indice = (!soloSinIndice && indiceParam != null)
                ? indiceParam.setScale(2, RoundingMode.HALF_UP)
                : null;

        List<Cristal> rows = cristalRepository.buscarMatrizExacta(
                material.name(),
                baseOptica.name(),
                tratamientosCsv,
                indice,
                soloSinIndice
        );
        Map<Long, String> marcasMap = resolveMarcaNames(rows);
        return rows.stream()
                .map(c -> CristalDTO.fromEntity(c, c.getMarcaId() != null ? marcasMap.get(c.getMarcaId()) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumenCristalesResponse obtenerResumenAgrupado() {
        List<Cristal> activos = cristalRepository.findByActivoTrueOrderByMaterialAscBaseOpticaAscEsferaAscCilindroAsc();

        record SubKey(BaseOptica base, List<String> tratamientos) {}
        class Acc {
            int skus;
            int unidades;
            long costo;
            long venta;
        }
        class MatAcc {
            int skus;
            int unidades;
            long costo;
            long venta;
            Map<SubKey, Acc> subgrupos = new LinkedHashMap<>();
        }

        Map<MaterialCristal, MatAcc> byMaterial = new LinkedHashMap<>();
        for (MaterialCristal m : MaterialCristal.values()) {
            byMaterial.put(m, new MatAcc());
        }

        int totalUnidades = 0;
        long totalCosto = 0L;
        long totalVenta = 0L;

        for (Cristal c : activos) {
            int stock = c.getStock();
            long subCosto = Math.multiplyExact(c.getCostoClp(), (long) stock);
            long ventaUnit = c.getPrecioVentaClp() != null ? c.getPrecioVentaClp() : 0L;
            long subVenta = Math.multiplyExact(ventaUnit, (long) stock);

            totalUnidades += stock;
            totalCosto = Math.addExact(totalCosto, subCosto);
            totalVenta = Math.addExact(totalVenta, subVenta);

            MatAcc mAcc = byMaterial.get(c.getMaterial());
            mAcc.skus++;
            mAcc.unidades += stock;
            mAcc.costo = Math.addExact(mAcc.costo, subCosto);
            mAcc.venta = Math.addExact(mAcc.venta, subVenta);

            List<String> trats = c.getTratamientosList().stream().sorted().toList();
            SubKey subKey = new SubKey(c.getBaseOptica(), trats);
            Acc sAcc = mAcc.subgrupos.computeIfAbsent(subKey, k -> new Acc());
            sAcc.skus++;
            sAcc.unidades += stock;
            sAcc.costo = Math.addExact(sAcc.costo, subCosto);
            sAcc.venta = Math.addExact(sAcc.venta, subVenta);
        }

        List<ResumenMaterialCristalDTO> materiales = new ArrayList<>();
        for (Map.Entry<MaterialCristal, MatAcc> entry : byMaterial.entrySet()) {
            MaterialCristal mat = entry.getKey();
            MatAcc mAcc = entry.getValue();
            if (mAcc.skus == 0) {
                continue;
            }
            List<ResumenSubgrupoCristalDTO> subgrupos = mAcc.subgrupos.entrySet().stream()
                    .map(se -> {
                        SubKey sk = se.getKey();
                        Acc sa = se.getValue();
                        return new ResumenSubgrupoCristalDTO(
                                buildSubgrupoEtiqueta(mat, sk.base(), sk.tratamientos()),
                                sk.base(),
                                sk.tratamientos(),
                                sa.skus,
                                sa.unidades,
                                sa.costo,
                                sa.venta
                        );
                    })
                    .sorted(Comparator.comparingInt(ResumenSubgrupoCristalDTO::unidades).reversed()
                            .thenComparing(ResumenSubgrupoCristalDTO::etiqueta))
                    .toList();

            materiales.add(new ResumenMaterialCristalDTO(
                    mat,
                    materialEtiqueta(mat),
                    mAcc.skus,
                    mAcc.unidades,
                    mAcc.costo,
                    mAcc.venta,
                    subgrupos
            ));
        }

        materiales.sort(Comparator.comparingInt(ResumenMaterialCristalDTO::totalUnidades).reversed());

        return new ResumenCristalesResponse(
                Instant.now(),
                activos.size(),
                totalUnidades,
                totalCosto,
                totalVenta,
                materiales
        );
    }

    @Transactional(readOnly = true)
    public CristalDTO obtenerPorId(Long id) {
        Cristal cristal = findActivoOrThrow(id);
        return toDto(cristal);
    }

    @Transactional
    public CristalDTO crear(CristalRequest request, String usuario, OrigenMovimiento origen, String nota) {
        Marca marca = marcaService.resolverOpcionalParaCristal(request.marcaId());
        BigDecimal esfera = validateQuarterDiopter(request.esfera(), "esfera", -20, 20);
        BigDecimal cilindro = validateQuarterDiopter(
                request.cilindro() != null ? request.cilindro() : BigDecimal.ZERO,
                "cilindro",
                -10,
                10
        );
        BigDecimal indice = request.indice() != null ? request.indice().setScale(2, RoundingMode.HALF_UP) : null;
        BaseOptica baseOptica = request.baseOptica() != null ? request.baseOptica() : BaseOptica.BLANCO;
        List<String> tratamientos = normalizeTratamientos(request.tratamientos());
        String tratamientosCsv = String.join(",", tratamientos);
        String nombreProducto = request.nombreProducto() != null ? request.nombreProducto().trim() : "";
        long costo = request.costo() != null ? request.costo() : 0L;
        Long marcaId = marca != null ? marca.getId() : null;

        if (cristalRepository.existsActivoBySku(
                request.material().name(),
                indice,
                baseOptica.name(),
                tratamientosCsv,
                esfera,
                cilindro,
                request.diametro(),
                marcaId,
                nombreProducto,
                null
        )) {
            throw ApiException.duplicateCristal();
        }

        Cristal cristal = new Cristal(
                marcaId,
                request.material(),
                indice,
                baseOptica,
                tratamientos,
                esfera,
                cilindro,
                request.diametro(),
                nombreProducto,
                costo,
                request.precioVenta(),
                request.stock()
        );
        Cristal saved = cristalRepository.save(cristal);

        if (saved.getStock() > 0) {
            movimientoCristalRepository.save(new MovimientoCristal(
                    saved,
                    usuario,
                    saved.getStock(),
                    saved.getStock(),
                    origen != null ? origen : OrigenMovimiento.CREACION,
                    nota != null ? nota : "Alta inicial de cristal"
            ));
        }

        return CristalDTO.fromEntity(saved, marca != null ? marca.getNombre() : null);
    }

    @Transactional
    public CristalDTO actualizar(Long id, CristalRequest request, String usuario) {
        Cristal existing = findActivoOrThrow(id);

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new OptimisticLockingFailureException("Versión desactualizada para cristal " + id);
        }

        Marca marca = marcaService.resolverOpcionalParaCristal(request.marcaId());
        BigDecimal esfera = validateQuarterDiopter(request.esfera(), "esfera", -20, 20);
        BigDecimal cilindro = validateQuarterDiopter(
                request.cilindro() != null ? request.cilindro() : BigDecimal.ZERO,
                "cilindro",
                -10,
                10
        );
        BigDecimal indice = request.indice() != null ? request.indice().setScale(2, RoundingMode.HALF_UP) : null;
        BaseOptica baseOptica = request.baseOptica() != null ? request.baseOptica() : BaseOptica.BLANCO;
        List<String> tratamientos = normalizeTratamientos(request.tratamientos());
        String tratamientosCsv = String.join(",", tratamientos);
        String nombreProducto = request.nombreProducto() != null ? request.nombreProducto().trim() : "";
        long costo = request.costo() != null ? request.costo() : existing.getCostoClp();
        Long marcaId = marca != null ? marca.getId() : null;

        if (cristalRepository.existsActivoBySku(
                request.material().name(),
                indice,
                baseOptica.name(),
                tratamientosCsv,
                esfera,
                cilindro,
                request.diametro(),
                marcaId,
                nombreProducto,
                id
        )) {
            throw ApiException.duplicateCristal();
        }

        int stockAnterior = existing.getStock();
        int stockNuevo = request.stock();

        existing.setMarcaId(marcaId);
        existing.setMaterial(request.material());
        existing.setIndice(indice);
        existing.setBaseOptica(baseOptica);
        existing.setTratamientosList(tratamientos);
        existing.setEsfera(esfera);
        existing.setCilindro(cilindro);
        existing.setDiametro(request.diametro());
        existing.setNombreProducto(nombreProducto);
        existing.setCostoClp(costo);
        existing.setPrecioVentaClp(request.precioVenta());
        existing.setStock(stockNuevo);

        Cristal saved = cristalRepository.saveAndFlush(existing);

        int delta = stockNuevo - stockAnterior;
        if (delta != 0) {
            movimientoCristalRepository.save(new MovimientoCristal(
                    saved,
                    usuario,
                    delta,
                    stockNuevo,
                    OrigenMovimiento.EDICION,
                    "Ajuste mediante edición de ficha de cristal"
            ));
        }

        return CristalDTO.fromEntity(saved, marca != null ? marca.getNombre() : null);
    }

    @Transactional
    public void eliminarLogico(Long id) {
        Cristal existing = findActivoOrThrow(id);
        existing.setActivo(false);
        cristalRepository.save(existing);
    }

    @Transactional
    public CristalDTO ajustarStock(
            Long id,
            int delta,
            String usuario,
            OrigenMovimiento origen,
            String nota
    ) {
        if (delta == 0) {
            throw ApiException.badRequest("DELTA_CERO", "El ajuste de stock (delta) no puede ser 0.");
        }

        int updated = cristalRepository.ajustarStockAtomico(id, delta);
        if (updated == 0) {
            Cristal existing = findActivoOrThrow(id);
            throw ApiException.stockInsuficiente(existing.getStock(), delta);
        }

        Cristal actualizado = findActivoOrThrow(id);
        movimientoCristalRepository.save(new MovimientoCristal(
                actualizado,
                usuario,
                delta,
                actualizado.getStock(),
                origen != null ? origen : OrigenMovimiento.MANUAL,
                normalizeOptional(nota)
        ));

        return toDto(actualizado);
    }

    @Transactional(readOnly = true)
    public List<MovimientoCristalDTO> listarMovimientosRecientes(Integer limitParam) {
        int limit = normalizeLimit(limitParam, 30, MAX_MOVIMIENTOS_LIMIT);
        return movimientoCristalRepository.findRecientes(PageRequest.of(0, limit))
                .stream()
                .map(MovimientoCristalDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public BalanceCristalesResponse obtenerBalance() {
        List<Cristal> activos = cristalRepository.findByActivoTrueOrderByMaterialAscBaseOpticaAscEsferaAscCilindroAsc();
        int umbralStockBajo = appProperties.inventario() != null
                ? Math.max(2, appProperties.inventario().stockBajoUmbral())
                : 2;

        int totalUnidades = 0;
        long valorizacionCostoTotal = 0L;
        long valorizacionVentaTotal = 0L;
        int sinStockCount = 0;
        int stockBajoCount = 0;

        record FamilyKey(TipoOptico tipo, MaterialCristal material, BaseOptica base, List<String> tratamientos) {}
        class FamilyAcc {
            int skus;
            int unidades;
            long costo;
            long venta;
        }

        Map<FamilyKey, FamilyAcc> grupos = new LinkedHashMap<>();

        for (Cristal c : activos) {
            int stock = c.getStock();
            long costoUnit = c.getCostoClp();
            long ventaUnit = c.getPrecioVentaClp() != null ? c.getPrecioVentaClp() : 0L;
            long subCosto = Math.multiplyExact(costoUnit, (long) stock);
            long subVenta = Math.multiplyExact(ventaUnit, (long) stock);

            totalUnidades += stock;
            valorizacionCostoTotal = Math.addExact(valorizacionCostoTotal, subCosto);
            valorizacionVentaTotal = Math.addExact(valorizacionVentaTotal, subVenta);

            if (stock == 0) {
                sinStockCount++;
            } else if (stock <= umbralStockBajo) {
                stockBajoCount++;
            }

            List<String> tratsOrdenados = c.getTratamientosList().stream().sorted().toList();
            FamilyKey key = new FamilyKey(c.getTipoOpticoEfectivo(), c.getMaterial(), c.getBaseOptica(), tratsOrdenados);
            FamilyAcc acc = grupos.computeIfAbsent(key, k -> new FamilyAcc());
            acc.skus++;
            acc.unidades += stock;
            acc.costo = Math.addExact(acc.costo, subCosto);
            acc.venta = Math.addExact(acc.venta, subVenta);
        }

        List<BalanceCristalFamiliaDTO> familias = new ArrayList<>();
        for (Map.Entry<FamilyKey, FamilyAcc> entry : grupos.entrySet()) {
            FamilyKey k = entry.getKey();
            FamilyAcc acc = entry.getValue();
            familias.add(new BalanceCristalFamiliaDTO(
                    buildFamiliaEtiqueta(k.tipo(), k.material(), k.base(), k.tratamientos()),
                    k.tipo(),
                    k.material(),
                    k.base(),
                    k.tratamientos(),
                    acc.skus,
                    acc.unidades,
                    acc.costo,
                    acc.venta
            ));
        }

        familias.sort(Comparator.comparingLong(BalanceCristalFamiliaDTO::valorizacionCostoClp).reversed()
                .thenComparing(BalanceCristalFamiliaDTO::familiaEtiqueta));

        return new BalanceCristalesResponse(
                Instant.now(),
                activos.size(),
                totalUnidades,
                valorizacionCostoTotal,
                valorizacionVentaTotal,
                sinStockCount,
                stockBajoCount,
                familias
        );
    }

    private Cristal findActivoOrThrow(Long id) {
        return cristalRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> ApiException.notFound("No se encontró el cristal activo con id " + id + "."));
    }

    private CristalDTO toDto(Cristal c) {
        String marcaNombre = null;
        if (c.getMarcaId() != null) {
            marcaNombre = marcaRepository.findById(c.getMarcaId()).map(Marca::getNombre).orElse(null);
        }
        return CristalDTO.fromEntity(c, marcaNombre);
    }

    private Map<Long, String> resolveMarcaNames(List<Cristal> cristales) {
        Set<Long> ids = cristales.stream()
                .map(Cristal::getMarcaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>();
        for (Marca m : marcaRepository.findAllById(ids)) {
            map.put(m.getId(), m.getNombre());
        }
        return map;
    }

    private BigDecimal normalizeOptionalDiopter(BigDecimal value, String campo, int min, int max) {
        if (value == null) {
            return null;
        }
        return validateQuarterDiopter(value, campo, min, max);
    }

    private BigDecimal validateQuarterDiopter(BigDecimal value, String campo, int min, int max) {
        if (value == null) {
            throw ApiException.badRequest("DIOPTRIA_REQUERIDA", "El campo " + campo + " es obligatorio.");
        }
        BigDecimal scaled = value.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.valueOf(min)) < 0 || scaled.compareTo(BigDecimal.valueOf(max)) > 0) {
            throw ApiException.badRequest(
                    "DIOPTRIA_FUERA_DE_RANGO",
                    "El campo " + campo + " debe estar entre " + min + ".00 y +" + max + ".00."
            );
        }
        BigDecimal cents = scaled.multiply(HUNDRED).abs();
        if (cents.remainder(QUARTER_STEP_CENTS).compareTo(BigDecimal.ZERO) != 0) {
            throw ApiException.badRequest(
                    "DIOPTRIA_NO_CUARTO",
                    "El campo " + campo + " (" + scaled + ") debe ser múltiplo de 0.25."
            );
        }
        return scaled;
    }

    private List<String> normalizeTratamientos(List<String> rawList) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (String item : rawList) {
            if (item == null || item.isBlank()) {
                continue;
            }
            for (String token : item.split(",")) {
                if (token.isBlank()) {
                    continue;
                }
                TratamientoCristal parsed = TratamientoCristal.fromRaw(token);
                if (parsed == null) {
                    throw ApiException.badRequest(
                            "TRATAMIENTO_INVALIDO",
                            "Tratamiento no reconocido: '" + token.trim() + "'. Valores permitidos: AR, FILTRO_AZUL, POLARIZADO, UV, HIDROFOBICO, ESPEJADO."
                    );
                }
                sorted.add(parsed.name());
            }
        }
        return List.copyOf(sorted);
    }

    private String materialEtiqueta(MaterialCristal material) {
        return switch (material) {
            case ORGANICO -> "Orgánico";
            case MINERAL -> "Mineral";
            case POLICARBONATO -> "Policarbonato";
            case TRIVEX -> "Trivex";
        };
    }

    private String baseEtiqueta(BaseOptica base) {
        return switch (base) {
            case BLANCO -> "Blanco";
            case FOTO_GRIS -> "Foto Gris";
            case FOTO_CAFE -> "Foto Café";
            case SOLAR -> "Solar";
        };
    }

    private String formatTratamientos(List<String> tratamientos) {
        return tratamientos.stream()
                .map(t -> switch (t) {
                    case "FILTRO_AZUL" -> "Filtro Azul";
                    case "HIDROFOBICO" -> "Hidrofóbico";
                    case "POLARIZADO" -> "Polarizado";
                    case "ESPEJADO" -> "Espejado";
                    default -> t;
                })
                .collect(Collectors.joining(" + "));
    }

    private String buildSubgrupoEtiqueta(MaterialCristal material, BaseOptica base, List<String> tratamientos) {
        String matTxt = materialEtiqueta(material);
        String baseTxt = baseEtiqueta(base);
        if (tratamientos.isEmpty()) {
            return matTxt + " " + baseTxt;
        }
        String tratsTxt = formatTratamientos(tratamientos);
        if (base == BaseOptica.BLANCO) {
            return matTxt + " " + tratsTxt;
        }
        return matTxt + " " + baseTxt + " + " + tratsTxt;
    }

    private String buildFamiliaEtiqueta(
            TipoOptico tipo,
            MaterialCristal material,
            BaseOptica base,
            List<String> tratamientos
    ) {
        String tipoTxt = switch (tipo) {
            case ESFERICO -> "Esférico";
            case CILINDRICO -> "Cilíndrico";
            case COMBINADO -> "Combinado";
        };
        String matTxt = materialEtiqueta(material);
        String baseTxt = baseEtiqueta(base);
        if (tratamientos.isEmpty()) {
            return tipoTxt + " · " + matTxt + " " + baseTxt;
        }
        return tipoTxt + " · " + matTxt + " " + baseTxt + " (" + formatTratamientos(tratamientos) + ")";
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private int normalizeLimit(Integer value, int defaultLimit, int maxLimit) {
        if (value == null || value <= 0) {
            return defaultLimit;
        }
        return Math.min(value, maxLimit);
    }
}
