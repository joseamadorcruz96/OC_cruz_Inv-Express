package com.opticacruz.inventario.armazon;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import com.opticacruz.inventario.marca.Marca;
import com.opticacruz.inventario.marca.MarcaService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ArmazonService {

    private static final int DEFAULT_SEARCH_LIMIT = 30;
    private static final int MAX_SEARCH_LIMIT = 500;
    private static final int MAX_MOVIMIENTOS_LIMIT = 100;

    private final ArmazonRepository armazonRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final MarcaService marcaService;
    private final AppProperties appProperties;

    public ArmazonService(
            ArmazonRepository armazonRepository,
            MovimientoStockRepository movimientoStockRepository,
            MarcaService marcaService,
            AppProperties appProperties
    ) {
        this.armazonRepository = armazonRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.marcaService = marcaService;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<ArmazonDTO> buscar(String query, Integer limitParam) {
        return buscar(query, null, null, null, null, limitParam);
    }

    @Transactional(readOnly = true)
    public List<ArmazonDTO> buscar(String query, Long marcaId, UbicacionArmazon ubicacion, Integer limitParam) {
        return buscar(query, marcaId, ubicacion, null, null, limitParam);
    }

    @Transactional(readOnly = true)
    public List<ArmazonDTO> buscar(
            String query,
            Long marcaId,
            UbicacionArmazon ubicacion,
            List<TipoArmazon> tipos,
            List<MaterialArmazon> materiales,
            Integer limitParam
    ) {
        int defaultLimit = marcaId != null ? 500 : DEFAULT_SEARCH_LIMIT;
        int limit = normalizeLimit(limitParam, defaultLimit, MAX_SEARCH_LIMIT);
        String ubicacionParam = ubicacion != null ? ubicacion.name() : null;
        String tiposCsv = joinEnumNames(tipos);
        String materialesCsv = joinEnumNames(materiales);

        List<Armazon> resultados;
        if (query == null || query.isBlank()) {
            if (marcaId == null && ubicacionParam == null && tiposCsv == null && materialesCsv == null) {
                resultados = armazonRepository.findByActivoTrueOrderByActualizadoEnDesc(PageRequest.of(0, limit));
            } else {
                resultados = armazonRepository.listarFiltrados(marcaId, ubicacionParam, tiposCsv, materialesCsv, limit);
            }
        } else {
            resultados = armazonRepository.buscarPredictivo(
                    query.trim(),
                    marcaId,
                    ubicacionParam,
                    tiposCsv,
                    materialesCsv,
                    limit
            );
        }
        return resultados.stream().map(ArmazonDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<ResumenMarcaArmazonDTO> obtenerResumenPorMarca() {
        List<Armazon> activos = armazonRepository.findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc();
        class BrandAcc {
            Long marcaId;
            String marca;
            int totalModelos;
            int totalUnidades;
            int unidadesSala;
            int unidadesBodega;
            int modelosOpticos;
            int modelosSol;
            long costoTotal;
            long ventaTotal;
        }
        Map<Long, BrandAcc> byBrand = new LinkedHashMap<>();
        for (Armazon a : activos) {
            BrandAcc acc = byBrand.computeIfAbsent(a.getMarcaId(), id -> {
                BrandAcc b = new BrandAcc();
                b.marcaId = a.getMarcaId();
                b.marca = a.getMarca();
                return b;
            });
            int stock = a.getStock();
            acc.totalModelos++;
            acc.totalUnidades += stock;
            if (a.getUbicacion() == UbicacionArmazon.BODEGA) {
                acc.unidadesBodega += stock;
            } else {
                acc.unidadesSala += stock;
            }
            if (a.getTipoArmazon() == TipoArmazon.SOL) {
                acc.modelosSol++;
            } else {
                acc.modelosOpticos++;
            }
            acc.costoTotal = Math.addExact(acc.costoTotal, Math.multiplyExact(a.getCostoClp(), (long) stock));
            acc.ventaTotal = Math.addExact(acc.ventaTotal, Math.multiplyExact(a.getPrecioClp(), (long) stock));
        }

        return byBrand.values().stream()
                .map(b -> new ResumenMarcaArmazonDTO(
                        b.marcaId,
                        b.marca,
                        b.totalModelos,
                        b.totalUnidades,
                        b.unidadesSala,
                        b.unidadesBodega,
                        b.modelosOpticos,
                        b.modelosSol,
                        b.costoTotal,
                        b.ventaTotal
                ))
                .sorted(Comparator.comparingInt(ResumenMarcaArmazonDTO::totalUnidades).reversed()
                        .thenComparing(ResumenMarcaArmazonDTO::marca, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public SyncResponse sincronizar(Instant desde) {
        Instant ahora = Instant.now();
        List<Armazon> items = (desde == null)
                ? armazonRepository.findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc()
                : armazonRepository.findByActualizadoEnAfterOrderByActualizadoEnAsc(desde);

        return new SyncResponse(ahora, items.stream().map(ArmazonDTO::fromEntity).toList());
    }

    @Transactional(readOnly = true)
    public ArmazonDTO obtenerPorId(Long id) {
        return ArmazonDTO.fromEntity(findActivoOrThrow(id));
    }

    @Transactional
    public ArmazonDTO crear(ArmazonRequest request, String usuario, OrigenMovimiento origen, String nota) {
        Marca marca = marcaService.resolverParaArmazon(request.marcaId(), request.marca());
        String codigoModelo = request.codigoModelo().trim();
        String variante = normalizeVariante(request.variante());
        String proveedor = normalizeOptional(request.proveedor());
        long costo = request.costo() != null ? request.costo() : 0L;
        UbicacionArmazon ubicacion = request.ubicacion() != null ? request.ubicacion() : UbicacionArmazon.SALA_VENTA;
        TipoArmazon tipo = request.tipoArmazon() != null ? request.tipoArmazon() : TipoArmazon.OPTICO;
        MaterialArmazon material = request.materialArmazon() != null
                ? request.materialArmazon()
                : MaterialArmazon.NO_ESPECIFICADO;

        if (armazonRepository.existsActivoByIdentidad(marca.getId(), codigoModelo, variante, ubicacion.name(), null)) {
            throw ApiException.duplicateArmazon(marca.getNombre(), codigoModelo, variante, ubicacion.name());
        }

        Armazon armazon = new Armazon(
                marca.getId(),
                marca.getNombre(),
                codigoModelo,
                variante,
                request.precio(),
                costo,
                request.stock(),
                ubicacion,
                tipo,
                material,
                proveedor
        );
        Armazon saved = armazonRepository.save(armazon);

        if (saved.getStock() > 0) {
            movimientoStockRepository.save(new MovimientoStock(
                    saved,
                    usuario,
                    saved.getStock(),
                    saved.getStock(),
                    origen != null ? origen : OrigenMovimiento.CREACION,
                    nota != null ? nota : "Alta inicial de armazón"
            ));
        }

        return ArmazonDTO.fromEntity(saved);
    }

    @Transactional
    public ArmazonDTO actualizar(Long id, ArmazonRequest request, String usuario) {
        Armazon existing = findActivoOrThrow(id);

        if (request.version() != null && !request.version().equals(existing.getVersion())) {
            throw new OptimisticLockingFailureException("Versión desactualizada para armazón " + id);
        }

        Marca marca = marcaService.resolverParaArmazon(request.marcaId(), request.marca());
        String codigoModelo = request.codigoModelo().trim();
        String variante = normalizeVariante(request.variante());
        String proveedor = normalizeOptional(request.proveedor());
        long costo = request.costo() != null ? request.costo() : existing.getCostoClp();
        UbicacionArmazon ubicacion = request.ubicacion() != null ? request.ubicacion() : existing.getUbicacion();
        TipoArmazon tipo = request.tipoArmazon() != null ? request.tipoArmazon() : existing.getTipoArmazon();
        MaterialArmazon material = request.materialArmazon() != null
                ? request.materialArmazon()
                : existing.getMaterialArmazon();

        if (armazonRepository.existsActivoByIdentidad(marca.getId(), codigoModelo, variante, ubicacion.name(), id)) {
            throw ApiException.duplicateArmazon(marca.getNombre(), codigoModelo, variante, ubicacion.name());
        }

        int stockAnterior = existing.getStock();
        int stockNuevo = request.stock();

        existing.setMarcaId(marca.getId());
        existing.setMarca(marca.getNombre());
        existing.setCodigoModelo(codigoModelo);
        existing.setVariante(variante);
        existing.setPrecioClp(request.precio());
        existing.setCostoClp(costo);
        existing.setUbicacion(ubicacion);
        existing.setTipoArmazon(tipo);
        existing.setMaterialArmazon(material);
        existing.setStock(stockNuevo);
        existing.setProveedor(proveedor);

        Armazon saved = armazonRepository.saveAndFlush(existing);

        int delta = stockNuevo - stockAnterior;
        if (delta != 0) {
            movimientoStockRepository.save(new MovimientoStock(
                    saved,
                    usuario,
                    delta,
                    stockNuevo,
                    OrigenMovimiento.EDICION,
                    "Ajuste mediante edición de ficha"
            ));
        }

        return ArmazonDTO.fromEntity(saved);
    }

    @Transactional
    public void eliminarLogico(Long id) {
        Armazon existing = findActivoOrThrow(id);
        existing.setActivo(false);
        armazonRepository.save(existing);
    }

    @Transactional
    public ArmazonDTO ajustarStock(
            Long id,
            int delta,
            String usuario,
            OrigenMovimiento origen,
            String nota
    ) {
        if (delta == 0) {
            throw ApiException.badRequest("DELTA_CERO", "El ajuste de stock (delta) no puede ser 0.");
        }

        int updated = armazonRepository.ajustarStockAtomico(id, delta);
        if (updated == 0) {
            Armazon existing = findActivoOrThrow(id);
            throw ApiException.stockInsuficiente(existing.getStock(), delta);
        }

        Armazon actualizado = findActivoOrThrow(id);
        movimientoStockRepository.save(new MovimientoStock(
                actualizado,
                usuario,
                delta,
                actualizado.getStock(),
                origen != null ? origen : OrigenMovimiento.MANUAL,
                normalizeOptional(nota)
        ));

        return ArmazonDTO.fromEntity(actualizado);
    }

    @Transactional(readOnly = true)
    public List<MovimientoStockDTO> listarMovimientosRecientes(Integer limitParam) {
        int limit = normalizeLimit(limitParam, 30, MAX_MOVIMIENTOS_LIMIT);
        return movimientoStockRepository.findRecientes(PageRequest.of(0, limit))
                .stream()
                .map(MovimientoStockDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public BalanceResponse obtenerBalance() {
        List<Armazon> activos = armazonRepository.findByActivoTrueOrderByMarcaAscCodigoModeloAscVarianteAsc();
        int umbralStockBajo = appProperties.inventario() != null
                ? appProperties.inventario().stockBajoUmbral()
                : 1;

        int totalUnidades = 0;
        long valorizacionTotal = 0L;
        long valorizacionCostoTotal = 0L;
        int sinStockCount = 0;
        int stockBajoCount = 0;

        List<BalanceItemDTO> items = activos.stream().map(a -> {
            long precio = a.getPrecioClp();
            long costo = a.getCostoClp();
            int stock = a.getStock();
            long subtotal = Math.multiplyExact(precio, (long) stock);
            long subtotalCosto = Math.multiplyExact(costo, (long) stock);
            return new BalanceItemDTO(
                    a.getId(),
                    a.getMarcaId(),
                    a.getMarca(),
                    a.getCodigoModelo(),
                    a.getVariante(),
                    a.getUbicacion(),
                    precio,
                    costo,
                    stock,
                    subtotal,
                    subtotalCosto,
                    a.getProveedor()
            );
        }).toList();

        for (BalanceItemDTO item : items) {
            totalUnidades += item.stock();
            valorizacionTotal = Math.addExact(valorizacionTotal, item.subtotalClp());
            valorizacionCostoTotal = Math.addExact(valorizacionCostoTotal, item.subtotalCostoClp());
            if (item.stock() == 0) {
                sinStockCount++;
            } else if (item.stock() <= umbralStockBajo) {
                stockBajoCount++;
            }
        }

        return new BalanceResponse(
                Instant.now(),
                items.size(),
                totalUnidades,
                valorizacionTotal,
                valorizacionCostoTotal,
                sinStockCount,
                stockBajoCount,
                items
        );
    }

    private Armazon findActivoOrThrow(Long id) {
        return armazonRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> ApiException.notFound("No se encontró el armazón activo con id " + id + "."));
    }

    private String joinEnumNames(List<? extends Enum<?>> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        String joined = list.stream().map(Enum::name).distinct().collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }

    private String normalizeVariante(String variante) {
        return variante == null ? "" : variante.trim();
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
