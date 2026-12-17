package com.opticacruz.inventario.edicion;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/edicion")
public class EdicionController {

    private final EdicionLoteService edicionService;

    public EdicionController(EdicionLoteService edicionService) {
        this.edicionService = edicionService;
    }

    @GetMapping("/borrador")
    public ResponseEntity<BorradorDTO> obtenerBorrador(
            @RequestParam(name = "ambito") AmbitoEdicion ambito,
            Authentication authentication
    ) {
        return edicionService.obtenerBorrador(resolveUser(authentication), ambito)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/borrador")
    public BorradorDTO guardarBorrador(
            @Valid @RequestBody BorradorRequest request,
            Authentication authentication
    ) {
        return edicionService.guardarBorrador(resolveUser(authentication), request);
    }

    @DeleteMapping("/borrador")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarBorrador(
            @RequestParam(name = "ambito") AmbitoEdicion ambito,
            Authentication authentication
    ) {
        edicionService.eliminarBorrador(resolveUser(authentication), ambito);
    }

    @PostMapping("/lotes/cristales")
    @ResponseStatus(HttpStatus.CREATED)
    public LoteModificacionCompletoDTO aplicarLoteCristales(
            @Valid @RequestBody LoteCristalesRequest request,
            Authentication authentication
    ) {
        return edicionService.aplicarLoteCristales(request, resolveUser(authentication));
    }

    @PostMapping("/lotes/armazones")
    @ResponseStatus(HttpStatus.CREATED)
    public LoteModificacionCompletoDTO aplicarLoteArmazones(
            @Valid @RequestBody LoteArmazonesRequest request,
            Authentication authentication
    ) {
        return edicionService.aplicarLoteArmazones(request, resolveUser(authentication));
    }

    @GetMapping("/historial")
    public List<LoteModificacionDTO> listarHistorial(
            @RequestParam(name = "ambito", required = false) AmbitoEdicion ambito,
            @RequestParam(name = "limit", required = false) Integer limit
    ) {
        return edicionService.listarHistorial(ambito, limit);
    }

    @GetMapping("/historial/{loteId}")
    public LoteModificacionCompletoDTO obtenerDetalleLote(@PathVariable Long loteId) {
        return edicionService.obtenerDetalleLote(loteId);
    }

    @PostMapping("/historial/{loteId}/revertir")
    public LoteModificacionDTO revertirLote(@PathVariable Long loteId, Authentication authentication) {
        return edicionService.revertirLote(loteId, resolveUser(authentication));
    }

    private String resolveUser(Authentication authentication) {
        return authentication != null ? authentication.getName() : "sistema";
    }
}
