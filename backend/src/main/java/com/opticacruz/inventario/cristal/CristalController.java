package com.opticacruz.inventario.cristal;

import com.opticacruz.inventario.armazon.AjusteStockRequest;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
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

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/cristales")
public class CristalController {

    private final CristalService cristalService;

    public CristalController(CristalService cristalService) {
        this.cristalService = cristalService;
    }

    @GetMapping("/buscar")
    public List<CristalDTO> buscar(
            @RequestParam(name = "esfera", required = false) BigDecimal esfera,
            @RequestParam(name = "cilindro", required = false) BigDecimal cilindro,
            @RequestParam(name = "incluirTransposicion", defaultValue = "true") boolean incluirTransposicion,
            @RequestParam(name = "material", required = false) MaterialCristal material,
            @RequestParam(name = "baseOptica", required = false) BaseOptica baseOptica,
            @RequestParam(name = "tipoOptico", required = false) TipoOptico tipoOptico,
            @RequestParam(name = "indice", required = false) BigDecimal indice,
            @RequestParam(name = "marcaId", required = false) Long marcaId,
            @RequestParam(name = "tratamientos", required = false) List<String> tratamientos,
            @RequestParam(name = "soloConStock", defaultValue = "false") boolean soloConStock,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "limit", required = false) Integer limit
    ) {
        return cristalService.buscar(
                esfera,
                cilindro,
                incluirTransposicion,
                material,
                baseOptica,
                tipoOptico,
                indice,
                marcaId,
                tratamientos,
                soloConStock,
                query,
                limit
        );
    }

    @GetMapping("/resumen")
    public ResumenCristalesResponse resumen() {
        return cristalService.obtenerResumenAgrupado();
    }

    @GetMapping("/matriz")
    public List<CristalDTO> matriz(
            @RequestParam(name = "material") MaterialCristal material,
            @RequestParam(name = "baseOptica", defaultValue = "BLANCO") BaseOptica baseOptica,
            @RequestParam(name = "tratamientos", required = false) List<String> tratamientos,
            @RequestParam(name = "indice", required = false) BigDecimal indice,
            @RequestParam(name = "soloSinIndice", defaultValue = "false") boolean soloSinIndice
    ) {
        return cristalService.obtenerMatrizExacta(material, baseOptica, tratamientos, indice, soloSinIndice);
    }

    @GetMapping("/balance")
    public BalanceCristalesResponse balance() {
        return cristalService.obtenerBalance();
    }

    @GetMapping("/movimientos")
    public List<MovimientoCristalDTO> movimientos(@RequestParam(name = "limit", required = false) Integer limit) {
        return cristalService.listarMovimientosRecientes(limit);
    }

    @GetMapping("/{id}")
    public CristalDTO obtenerPorId(@PathVariable Long id) {
        return cristalService.obtenerPorId(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CristalDTO crear(@Valid @RequestBody CristalRequest request, Authentication authentication) {
        return cristalService.crear(request, resolveUser(authentication), OrigenMovimiento.CREACION, null);
    }

    @PutMapping("/{id}")
    public CristalDTO actualizar(
            @PathVariable Long id,
            @Valid @RequestBody CristalRequest request,
            Authentication authentication
    ) {
        return cristalService.actualizar(id, request, resolveUser(authentication));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        cristalService.eliminarLogico(id);
    }

    @PatchMapping("/{id}/stock")
    public CristalDTO ajustarStock(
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

        return cristalService.ajustarStock(id, delta, resolveUser(authentication), origen, nota);
    }

    private String resolveUser(Authentication authentication) {
        return authentication != null ? authentication.getName() : "sistema";
    }
}
