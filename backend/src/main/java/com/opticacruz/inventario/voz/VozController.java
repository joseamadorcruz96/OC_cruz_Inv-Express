package com.opticacruz.inventario.voz;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/armazones/voz")
public class VozController {

    private final VozService vozService;

    public VozController(VozService vozService) {
        this.vozService = vozService;
    }

    /**
     * Flujo seguro por defecto: ejecutar=false devuelve preview + candidatos para confirmación de 1 toque.
     * Enviar ?ejecutar=true si el cliente desea ejecución directa.
     */
    @PostMapping
    public VozResponse procesarVoz(
            @Valid @RequestBody VozRequest request,
            @RequestParam(name = "ejecutar", defaultValue = "false") boolean ejecutar,
            Authentication authentication
    ) {
        String usuario = authentication != null ? authentication.getName() : "sistema";
        return vozService.procesarComando(request.texto(), ejecutar, usuario);
    }
}
