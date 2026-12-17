package com.opticacruz.inventario.edicion;

import com.opticacruz.inventario.armazon.Armazon;
import com.opticacruz.inventario.armazon.ArmazonRepository;
import com.opticacruz.inventario.armazon.MaterialArmazon;
import com.opticacruz.inventario.armazon.MovimientoStock;
import com.opticacruz.inventario.armazon.MovimientoStockRepository;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
import com.opticacruz.inventario.armazon.TipoArmazon;
import com.opticacruz.inventario.armazon.UbicacionArmazon;
import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.cristal.BaseOptica;
import com.opticacruz.inventario.cristal.Cristal;
import com.opticacruz.inventario.cristal.CristalRepository;
import com.opticacruz.inventario.cristal.MovimientoCristal;
import com.opticacruz.inventario.cristal.MovimientoCristalRepository;
import com.opticacruz.inventario.cristal.TratamientoCristal;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

@Service
public class EdicionLoteService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal QUARTER_CENTS = BigDecimal.valueOf(25);
    private static final int MAX_HISTORIAL_LIMIT = 100;

    private final BorradorEdicionRepository borradorRepository;
    private final LoteModificacionRepository loteRepository;
    private final LoteModificacionDetalleRepository detalleRepository;
    private final CristalRepository cristalRepository;
    private final MovimientoCristalRepository movimientoCristalRepository;
    private final ArmazonRepository armazonRepository;
    private final MovimientoStockRepository movimientoStockRepository;

    public EdicionLoteService(
            BorradorEdicionRepository borradorRepository,
            LoteModificacionRepository loteRepository,
            LoteModificacionDetalleRepository detalleRepository,
            CristalRepository cristalRepository,
            MovimientoCristalRepository movimientoCristalRepository,
            ArmazonRepository armazonRepository,
            MovimientoStockRepository movimientoStockRepository
    ) {
        this.borradorRepository = borradorRepository;
        this.loteRepository = loteRepository;
        this.detalleRepository = detalleRepository;
        this.cristalRepository = cristalRepository;
        this.movimientoCristalRepository = movimientoCristalRepository;
        this.armazonRepository = armazonRepository;
        this.movimientoStockRepository = movimientoStockRepository;
    }

    // =========================================================================
    // Borradores preliminares (autoguardado de emergencia y manual)
    // =========================================================================

    @Transactional(readOnly = true)
    public Optional<BorradorDTO> obtenerBorrador(String usuario, AmbitoEdicion ambito) {
        return borradorRepository.findByUsuarioAndAmbito(usuario, ambito)
                .map(BorradorDTO::fromEntity);
    }

    @Transactional
    public BorradorDTO guardarBorrador(String usuario, BorradorRequest request) {
        BorradorEdicion borrador = borradorRepository.findByUsuarioAndAmbito(usuario, request.ambito())
                .map(existing -> {
                    existing.setFiltrosJson(request.filtros());
                    existing.setCambiosJson(request.cambios());
                    existing.setActualizadoEn(Instant.now());
                    return existing;
                })
                .orElseGet(() -> new BorradorEdicion(
                        usuario,
                        request.ambito(),
                        request.filtros(),
                        request.cambios()
                ));
        return BorradorDTO.fromEntity(borradorRepository.save(borrador));
    }

    @Transactional
    public void eliminarBorrador(String usuario, AmbitoEdicion ambito) {
        borradorRepository.deleteByUsuarioAndAmbito(usuario, ambito);
    }

    // =========================================================================
    // Guardado atómico por lotes + Snapshots (Cristales)
    // =========================================================================

    @Transactional
    public LoteModificacionCompletoDTO aplicarLoteCristales(LoteCristalesRequest request, String usuario) {
        BaseOptica baseOptica = request.baseOptica() != null ? request.baseOptica() : BaseOptica.BLANCO;
        List<String> tratamientos = normalizeTratamientos(request.tratamientos());
        BigDecimal indice = request.indice() != null ? request.indice().setScale(2, RoundingMode.HALF_UP) : null;

        List<PreparedCristalChange> prepared = new ArrayList<>();
        int deltaNeto = 0;

        for (LoteCristalItemRequest item : request.items()) {
            BigDecimal esf = validateQuarter(item.esfera(), "esfera", -20, 20);
            BigDecimal cil = validateQuarter(item.cilindro(), "cilindro", -10, 10);
            int delta = item.deltaStock();
            boolean hasPriceChange = item.nuevoPrecioVenta() != null || item.nuevoCosto() != null;
            if (delta == 0 && !hasPriceChange) {
                continue;
            }

            Cristal entity;
            Map<String, Object> snapshotAntes;
            int stockAnterior;

            if (item.cristalId() != null) {
                entity = cristalRepository.findByIdAndActivoTrue(item.cristalId())
                        .orElseThrow(() -> ApiException.notFound("No se encontró el cristal activo con id " + item.cristalId() + "."));
                snapshotAntes = snapshotCristal(entity);
                stockAnterior = entity.getStock();
                int stockNuevo = stockAnterior + delta;
                if (stockNuevo < 0) {
                    throw ApiException.stockInsuficiente(stockAnterior, delta);
                }
                entity.setStock(stockNuevo);
                if (item.nuevoPrecioVenta() != null) {
                    entity.setPrecioVentaClp(item.nuevoPrecioVenta());
                }
                if (item.nuevoCosto() != null) {
                    entity.setCostoClp(item.nuevoCosto());
                }
                entity = cristalRepository.save(entity);
            } else {
                // Celda dióptrica nueva (stock 0 implícito en la grilla): solo permite creación con stock >= 0
                if (delta < 0) {
                    throw ApiException.stockInsuficiente(0, delta);
                }
                snapshotAntes = null;
                stockAnterior = 0;
                long costoInicial = item.nuevoCosto() != null ? item.nuevoCosto() : 0L;
                entity = new Cristal(
                        null,
                        request.material(),
                        indice,
                        baseOptica,
                        tratamientos,
                        esf,
                        cil,
                        null,
                        "",
                        costoInicial,
                        item.nuevoPrecioVenta(),
                        delta
                );
                entity = cristalRepository.save(entity);
            }

            int stockResultante = entity.getStock();
            deltaNeto += delta;

            if (delta != 0) {
                movimientoCristalRepository.save(new MovimientoCristal(
                        entity,
                        usuario,
                        delta,
                        stockResultante,
                        snapshotAntes == null ? OrigenMovimiento.CREACION : OrigenMovimiento.EDICION,
                        request.nota() != null && !request.nota().isBlank()
                                ? request.nota().trim()
                                : "Edición por lote en tabla de cristales"
                ));
            }

            prepared.add(new PreparedCristalChange(
                    entity.getId(),
                    buildEtiquetaCristal(entity),
                    snapshotAntes,
                    snapshotCristal(entity),
                    delta,
                    stockAnterior,
                    stockResultante
            ));
        }

        if (prepared.isEmpty()) {
            throw ApiException.badRequest("SIN_CAMBIOS", "No hay cambios efectivos para aplicar en el lote.");
        }

        Map<String, Object> filtros = request.filtrosAplicados() != null
                ? new LinkedHashMap<>(request.filtrosAplicados())
                : new LinkedHashMap<>();
        filtros.putIfAbsent("material", request.material().name());
        filtros.putIfAbsent("baseOptica", baseOptica.name());
        filtros.putIfAbsent("tratamientos", tratamientos);
        if (indice != null) {
            filtros.putIfAbsent("indice", indice.toPlainString());
        }

        LoteModificacion lote = loteRepository.save(new LoteModificacion(
                AmbitoEdicion.CRISTALES,
                usuario,
                filtros,
                prepared.size(),
                deltaNeto,
                normalizeOptional(request.nota())
        ));

        List<LoteModificacionDetalle> detalles = prepared.stream()
                .map(p -> new LoteModificacionDetalle(
                        lote,
                        p.entidadId(),
                        p.etiqueta(),
                        p.estadoAnterior(),
                        p.estadoPosterior(),
                        p.deltaStock(),
                        p.stockAnterior(),
                        p.stockResultante()
                ))
                .toList();
        List<LoteModificacionDetalle> savedDetalles = detalleRepository.saveAll(detalles);

        // Limpiar el borrador preliminar al finalizar exitosamente
        borradorRepository.deleteByUsuarioAndAmbito(usuario, AmbitoEdicion.CRISTALES);

        return new LoteModificacionCompletoDTO(
                LoteModificacionDTO.fromEntity(lote),
                savedDetalles.stream().map(LoteModificacionDetalleDTO::fromEntity).toList()
        );
    }

    // =========================================================================
    // Guardado atómico por lotes + Snapshots (Armazones)
    // =========================================================================

    @Transactional
    public LoteModificacionCompletoDTO aplicarLoteArmazones(LoteArmazonesRequest request, String usuario) {
        List<PreparedCristalChange> prepared = new ArrayList<>();
        int deltaNeto = 0;

        for (LoteArmazonItemRequest item : request.items()) {
            int delta = item.deltaStock();
            boolean hasAttrChange = item.nuevoPrecio() != null
                    || item.nuevoCosto() != null
                    || item.nuevoTipo() != null
                    || item.nuevoMaterial() != null;
            if (delta == 0 && !hasAttrChange) {
                continue;
            }

            Armazon armazon = armazonRepository.findByIdAndActivoTrue(item.armazonId())
                    .orElseThrow(() -> ApiException.notFound("No se encontró el armazón activo con id " + item.armazonId() + "."));

            Map<String, Object> snapshotAntes = snapshotArmazon(armazon);
            int stockAnterior = armazon.getStock();
            int stockNuevo = stockAnterior + delta;
            if (stockNuevo < 0) {
                throw ApiException.stockInsuficiente(stockAnterior, delta);
            }

            armazon.setStock(stockNuevo);
            if (item.nuevoPrecio() != null) {
                armazon.setPrecioClp(item.nuevoPrecio());
            }
            if (item.nuevoCosto() != null) {
                armazon.setCostoClp(item.nuevoCosto());
            }
            if (item.nuevoTipo() != null) {
                armazon.setTipoArmazon(item.nuevoTipo());
            }
            if (item.nuevoMaterial() != null) {
                armazon.setMaterialArmazon(item.nuevoMaterial());
            }

            Armazon saved = armazonRepository.save(armazon);
            deltaNeto += delta;

            if (delta != 0) {
                movimientoStockRepository.save(new MovimientoStock(
                        saved,
                        usuario,
                        delta,
                        saved.getStock(),
                        OrigenMovimiento.EDICION,
                        request.nota() != null && !request.nota().isBlank()
                                ? request.nota().trim()
                                : "Edición por lote en tabla de armazones"
                ));
            }

            prepared.add(new PreparedCristalChange(
                    saved.getId(),
                    buildEtiquetaArmazon(saved),
                    snapshotAntes,
                    snapshotArmazon(saved),
                    delta,
                    stockAnterior,
                    saved.getStock()
            ));
        }

        if (prepared.isEmpty()) {
            throw ApiException.badRequest("SIN_CAMBIOS", "No hay cambios efectivos para aplicar en el lote.");
        }

        LoteModificacion lote = loteRepository.save(new LoteModificacion(
                AmbitoEdicion.ARMAZONES,
                usuario,
                request.filtrosAplicados(),
                prepared.size(),
                deltaNeto,
                normalizeOptional(request.nota())
        ));

        List<LoteModificacionDetalle> detalles = prepared.stream()
                .map(p -> new LoteModificacionDetalle(
                        lote,
                        p.entidadId(),
                        p.etiqueta(),
                        p.estadoAnterior(),
                        p.estadoPosterior(),
                        p.deltaStock(),
                        p.stockAnterior(),
                        p.stockResultante()
                ))
                .toList();
        List<LoteModificacionDetalle> savedDetalles = detalleRepository.saveAll(detalles);

        borradorRepository.deleteByUsuarioAndAmbito(usuario, AmbitoEdicion.ARMAZONES);

        return new LoteModificacionCompletoDTO(
                LoteModificacionDTO.fromEntity(lote),
                savedDetalles.stream().map(LoteModificacionDetalleDTO::fromEntity).toList()
        );
    }

    // =========================================================================
    // Historial de Snapshots y Reversión desde Snapshot
    // =========================================================================

    @Transactional(readOnly = true)
    public List<LoteModificacionDTO> listarHistorial(AmbitoEdicion ambito, Integer limitParam) {
        int limit = normalizeLimit(limitParam, 30, MAX_HISTORIAL_LIMIT);
        List<LoteModificacion> lotes = (ambito == null)
                ? loteRepository.findAllByOrderByCreadoEnDesc(PageRequest.of(0, limit))
                : loteRepository.findByAmbitoOrderByCreadoEnDesc(ambito, PageRequest.of(0, limit));
        return lotes.stream().map(LoteModificacionDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public LoteModificacionCompletoDTO obtenerDetalleLote(Long loteId) {
        LoteModificacion lote = loteRepository.findById(loteId)
                .orElseThrow(() -> ApiException.notFound("No se encontró el lote de modificación #" + loteId + "."));
        List<LoteModificacionDetalleDTO> detalles = detalleRepository.findByLoteIdOrderByIdAsc(loteId)
                .stream()
                .map(LoteModificacionDetalleDTO::fromEntity)
                .toList();
        return new LoteModificacionCompletoDTO(LoteModificacionDTO.fromEntity(lote), detalles);
    }

    @Transactional
    public LoteModificacionDTO revertirLote(Long loteId, String usuario) {
        LoteModificacion lote = loteRepository.findById(loteId)
                .orElseThrow(() -> ApiException.notFound("No se encontró el lote de modificación #" + loteId + "."));

        if (Boolean.TRUE.equals(lote.getRevertido())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "LOTE_YA_REVERTIDO",
                    "Lote ya revertido",
                    "El lote #" + loteId + " ya fue revertido anteriormente."
            );
        }

        List<LoteModificacionDetalle> detalles = detalleRepository.findByLoteIdOrderByIdAsc(loteId);
        String notaReversion = "Reversión de lote #" + loteId;

        if (lote.getAmbito() == AmbitoEdicion.CRISTALES) {
            for (LoteModificacionDetalle d : detalles) {
                Cristal c = cristalRepository.findById(d.getEntidadId())
                        .orElseThrow(() -> ApiException.notFound("No se encontró el cristal #" + d.getEntidadId() + " para revertir."));
                int stockActual = c.getStock();
                Map<String, Object> prev = d.getEstadoAnterior();
                if (prev == null) {
                    // Registro creado en este lote: llevar a 0 y archivar lógicamente
                    c.setStock(0);
                    c.setActivo(false);
                    cristalRepository.save(c);
                    if (stockActual > 0) {
                        movimientoCristalRepository.save(new MovimientoCristal(
                                c, usuario, -stockActual, 0, OrigenMovimiento.DESHACER, notaReversion
                        ));
                    }
                } else {
                    int stockPrevio = extractInt(prev, "stock", d.getStockAnterior());
                    long costoPrevio = extractLong(prev, "costo", c.getCostoClp());
                    Long precioPrevio = extractNullableLong(prev, "precioVenta");
                    boolean activoPrevio = extractBoolean(prev, "activo", true);

                    c.setStock(stockPrevio);
                    c.setCostoClp(costoPrevio);
                    c.setPrecioVentaClp(precioPrevio);
                    c.setActivo(activoPrevio);
                    cristalRepository.save(c);

                    int deltaReversion = stockPrevio - stockActual;
                    if (deltaReversion != 0) {
                        movimientoCristalRepository.save(new MovimientoCristal(
                                c, usuario, deltaReversion, stockPrevio, OrigenMovimiento.DESHACER, notaReversion
                        ));
                    }
                }
            }
        } else {
            for (LoteModificacionDetalle d : detalles) {
                Armazon a = armazonRepository.findById(d.getEntidadId())
                        .orElseThrow(() -> ApiException.notFound("No se encontró el armazón #" + d.getEntidadId() + " para revertir."));
                int stockActual = a.getStock();
                Map<String, Object> prev = d.getEstadoAnterior();
                if (prev != null) {
                    int stockPrevio = extractInt(prev, "stock", d.getStockAnterior());
                    long precioPrevio = extractLong(prev, "precio", a.getPrecioClp());
                    long costoPrevio = extractLong(prev, "costo", a.getCostoClp());
                    boolean activoPrevio = extractBoolean(prev, "activo", true);

                    a.setStock(stockPrevio);
                    a.setPrecioClp(precioPrevio);
                    a.setCostoClp(costoPrevio);
                    a.setActivo(activoPrevio);
                    if (prev.get("ubicacion") instanceof String u) {
                        a.setUbicacion(UbicacionArmazon.valueOf(u));
                    }
                    if (prev.get("tipoArmazon") instanceof String t) {
                        a.setTipoArmazon(TipoArmazon.valueOf(t));
                    }
                    if (prev.get("materialArmazon") instanceof String m) {
                        a.setMaterialArmazon(MaterialArmazon.valueOf(m));
                    }
                    armazonRepository.save(a);

                    int deltaReversion = stockPrevio - stockActual;
                    if (deltaReversion != 0) {
                        movimientoStockRepository.save(new MovimientoStock(
                                a, usuario, deltaReversion, stockPrevio, OrigenMovimiento.DESHACER, notaReversion
                        ));
                    }
                }
            }
        }

        lote.setRevertido(true);
        lote.setRevertidoEn(Instant.now());
        lote.setRevertidoPor(usuario);
        return LoteModificacionDTO.fromEntity(loteRepository.save(lote));
    }

    // =========================================================================
    // Helpers internos
    // =========================================================================

    private record PreparedCristalChange(
            Long entidadId,
            String etiqueta,
            Map<String, Object> estadoAnterior,
            Map<String, Object> estadoPosterior,
            int deltaStock,
            int stockAnterior,
            int stockResultante
    ) {}

    private Map<String, Object> snapshotCristal(Cristal c) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", c.getId());
        map.put("material", c.getMaterial().name());
        map.put("indice", c.getIndice() != null ? c.getIndice().toPlainString() : null);
        map.put("baseOptica", c.getBaseOptica().name());
        map.put("tratamientos", c.getTratamientosList());
        map.put("esfera", c.getEsfera().toPlainString());
        map.put("cilindro", c.getCilindro().toPlainString());
        map.put("diametro", c.getDiametro());
        map.put("nombreProducto", c.getNombreProducto());
        map.put("costo", c.getCostoClp());
        map.put("precioVenta", c.getPrecioVentaClp());
        map.put("stock", c.getStock());
        map.put("activo", Boolean.TRUE.equals(c.getActivo()));
        return map;
    }

    private Map<String, Object> snapshotArmazon(Armazon a) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", a.getId());
        map.put("marcaId", a.getMarcaId());
        map.put("marca", a.getMarca());
        map.put("codigoModelo", a.getCodigoModelo());
        map.put("variante", a.getVariante());
        map.put("precio", a.getPrecioClp());
        map.put("costo", a.getCostoClp());
        map.put("stock", a.getStock());
        map.put("ubicacion", a.getUbicacion().name());
        map.put("tipoArmazon", a.getTipoArmazon().name());
        map.put("materialArmazon", a.getMaterialArmazon().name());
        map.put("proveedor", a.getProveedor());
        map.put("activo", Boolean.TRUE.equals(a.getActivo()));
        return map;
    }

    private String buildEtiquetaCristal(Cristal c) {
        String trats = c.getTratamientosList().isEmpty() ? "" : " [" + String.join("+", c.getTratamientosList()) + "]";
        String ind = c.getIndice() != null ? " " + c.getIndice().toPlainString() : "";
        String esf = (c.getEsfera().compareTo(BigDecimal.ZERO) > 0 ? "+" : "") + c.getEsfera().toPlainString();
        String cil = (c.getCilindro().compareTo(BigDecimal.ZERO) > 0 ? "+" : "") + c.getCilindro().toPlainString();
        String raw = c.getMaterial().name() + ind + " " + c.getBaseOptica().name() + trats
                + " · ESF " + esf + " / CIL " + cil;
        return raw.length() <= 180 ? raw : raw.substring(0, 180);
    }

    private String buildEtiquetaArmazon(Armazon a) {
        String var = (a.getVariante() != null && !a.getVariante().isBlank()) ? " · " + a.getVariante() : "";
        String raw = a.getMarca() + " " + a.getCodigoModelo() + var + " (" + a.getUbicacion().name() + ")";
        return raw.length() <= 180 ? raw : raw.substring(0, 180);
    }

    private BigDecimal validateQuarter(BigDecimal value, String campo, int min, int max) {
        if (value == null) {
            throw ApiException.badRequest("DIOPTRIA_REQUERIDA", "El campo " + campo + " es obligatorio.");
        }
        BigDecimal scaled = value.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.valueOf(min)) < 0 || scaled.compareTo(BigDecimal.valueOf(max)) > 0) {
            throw ApiException.badRequest("DIOPTRIA_FUERA_DE_RANGO", campo + " fuera de rango permitido.");
        }
        if (scaled.multiply(HUNDRED).abs().remainder(QUARTER_CENTS).compareTo(BigDecimal.ZERO) != 0) {
            throw ApiException.badRequest("DIOPTRIA_NO_CUARTO", campo + " debe ser múltiplo de 0.25.");
        }
        return scaled;
    }

    private List<String> normalizeTratamientos(List<String> rawList) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (String item : rawList) {
            if (item == null || item.isBlank()) continue;
            TratamientoCristal parsed = TratamientoCristal.fromRaw(item);
            if (parsed == null) {
                throw ApiException.badRequest("TRATAMIENTO_INVALIDO", "Tratamiento no reconocido: " + item);
            }
            sorted.add(parsed.name());
        }
        return List.copyOf(sorted);
    }

    private int extractInt(Map<String, Object> map, String key, int fallback) {
        Object val = map.get(key);
        if (val instanceof Number n) return n.intValue();
        return fallback;
    }

    private long extractLong(Map<String, Object> map, String key, long fallback) {
        Object val = map.get(key);
        if (val instanceof Number n) return n.longValue();
        return fallback;
    }

    private Long extractNullableLong(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof Number n) return n.longValue();
        return null;
    }

    private boolean extractBoolean(Map<String, Object> map, String key, boolean fallback) {
        Object val = map.get(key);
        if (val instanceof Boolean b) return b;
        return fallback;
    }

    private String normalizeOptional(String s) {
        if (s == null) return null;
        String trimmed = s.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private int normalizeLimit(Integer value, int defaultLimit, int maxLimit) {
        if (value == null || value <= 0) return defaultLimit;
        return Math.min(value, maxLimit);
    }
}
