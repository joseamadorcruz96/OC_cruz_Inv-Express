package com.opticacruz.inventario.armazon;

import com.opticacruz.inventario.config.ApiException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/armazones")
public class ArmazonController {

    private final ArmazonService armazonService;

    public ArmazonController(ArmazonService armazonService) {
        this.armazonService = armazonService;
    }

    @GetMapping("/buscar")
    public List<ArmazonDTO> buscar(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "marcaId", required = false) Long marcaId,
            @RequestParam(name = "ubicacion", required = false) UbicacionArmazon ubicacion,
            @RequestParam(name = "tipos", required = false) List<TipoArmazon> tipos,
            @RequestParam(name = "materiales", required = false) List<MaterialArmazon> materiales,
            @RequestParam(name = "limit", required = false) Integer limit
    ) {
        return armazonService.buscar(query, marcaId, ubicacion, tipos, materiales, limit);
    }

    @GetMapping("/resumen")
    public List<ResumenMarcaArmazonDTO> resumenPorMarca() {
        return armazonService.obtenerResumenPorMarca();
    }

    @GetMapping("/sync")
    public SyncResponse sync(@RequestParam(name = "desde", required = false) Instant desde) {
        return armazonService.sincronizar(desde);
    }

    @GetMapping("/balance")
    public BalanceResponse balance() {
        return armazonService.obtenerBalance();
    }

    @GetMapping("/movimientos")
    public List<MovimientoStockDTO> movimientos(@RequestParam(name = "limit", required = false) Integer limit) {
        return armazonService.listarMovimientosRecientes(limit);
    }

    @GetMapping("/{id}")
    public ArmazonDTO obtenerPorId(@PathVariable Long id) {
        return armazonService.obtenerPorId(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArmazonDTO crear(@Valid @RequestBody ArmazonRequest request, Authentication authentication) {
        return armazonService.crear(request, resolveUser(authentication), OrigenMovimiento.CREACION, null);
    }

    @PutMapping("/{id}")
    public ArmazonDTO actualizar(
            @PathVariable Long id,
            @Valid @RequestBody ArmazonRequest request,
            Authentication authentication
    ) {
        return armazonService.actualizar(id, request, resolveUser(authentication));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        armazonService.eliminarLogico(id);
    }

    @PatchMapping("/{id}/stock")
    public ArmazonDTO ajustarStock(
            @PathVariable Long id,
            @RequestParam(name = "delta", required = false) Integer deltaParam,
            @RequestParam(name = "origen", required = false) OrigenMovimiento origenParam,
            @RequestParam(name = "nota", required = false) String notaParam,
            @Valid @RequestBody(required = false) AjusteStockRequest body,
            Authentication authentication
    ) {
        Integer delta = deltaParam != null ? deltaParam : (body != null ? body.delta() : null);
        if (delta == null) {
            throw ApiException.badRequest("DELTA_REQUERIDO", "Debes indicar el parámetro 'delta'.");
        }
        OrigenMovimiento origen = origenParam != null
                ? origenParam
                : (body != null && body.origen() != null ? body.origen() : OrigenMovimiento.MANUAL);
        String nota = notaParam != null ? notaParam : (body != null ? body.nota() : null);

        return armazonService.ajustarStock(id, delta, resolveUser(authentication), origen, nota);
    }

    private String resolveUser(Authentication authentication) {
        return authentication != null ? authentication.getName() : "sistema";
    }
}
