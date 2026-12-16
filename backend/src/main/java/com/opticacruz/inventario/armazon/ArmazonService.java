package com.opticacruz.inventario.armazon;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ArmazonService {

    private static final int DEFAULT_SEARCH_LIMIT = 20;
    private static final int MAX_SEARCH_LIMIT = 50;
    private static final int MAX_MOVIMIENTOS_LIMIT = 100;

    private final ArmazonRepository armazonRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final AppProperties appProperties;

    public ArmazonService(
            ArmazonRepository armazonRepository,
            MovimientoStockRepository movimientoStockRepository,
            AppProperties appProperties
    ) {
        this.armazonRepository = armazonRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<ArmazonDTO> buscar(String query, Integer limitParam) {
        int limit = normalizeLimit(limitParam, DEFAULT_SEARCH_LIMIT, MAX_SEARCH_LIMIT);
        List<Armazon> resultados;
        if (query == null || query.isBlank()) {
            resultados = armazonRepository.findByActivoTrueOrderByActualizadoEnDesc(PageRequest.of(0, limit));
        } else {
            resultados = armazonRepository.buscarPredictivo(query.trim(), limit);
        }
        return resultados.stream().map(ArmazonDTO::fromEntity).toList();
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
        String marca = request.marca().trim();
        String codigoModelo = request.codigoModelo().trim();
        String variante = normalizeVariante(request.variante());
        String proveedor = normalizeOptional(request.proveedor());

        if (armazonRepository.existsActivoByIdentidad(marca, codigoModelo, variante, null)) {
            throw ApiException.duplicateArmazon(marca, codigoModelo, variante);
        }

        Armazon armazon = new Armazon(
                marca,
                codigoModelo,
                variante,
                request.precio(),
                request.stock(),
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

        String marca = request.marca().trim();
        String codigoModelo = request.codigoModelo().trim();
        String variante = normalizeVariante(request.variante());
        String proveedor = normalizeOptional(request.proveedor());

        if (armazonRepository.existsActivoByIdentidad(marca, codigoModelo, variante, id)) {
            throw ApiException.duplicateArmazon(marca, codigoModelo, variante);
        }

        int stockAnterior = existing.getStock();
        int stockNuevo = request.stock();

        existing.setMarca(marca);
        existing.setCodigoModelo(codigoModelo);
        existing.setVariante(variante);
        existing.setPrecioClp(request.precio());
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
        int sinStockCount = 0;
        int stockBajoCount = 0;

        List<BalanceItemDTO> items = activos.stream().map(a -> {
            long precio = a.getPrecioClp();
            int stock = a.getStock();
            long subtotal = Math.multiplyExact(precio, (long) stock);
            return new BalanceItemDTO(
                    a.getId(),
                    a.getMarca(),
                    a.getCodigoModelo(),
                    a.getVariante(),
                    precio,
                    stock,
                    subtotal,
                    a.getProveedor()
            );
        }).toList();

        for (BalanceItemDTO item : items) {
            totalUnidades += item.stock();
            valorizacionTotal = Math.addExact(valorizacionTotal, item.subtotalClp());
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
                sinStockCount,
                stockBajoCount,
                items
        );
    }

    private Armazon findActivoOrThrow(Long id) {
        return armazonRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> ApiException.notFound("No se encontró el armazón activo con id " + id + "."));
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
