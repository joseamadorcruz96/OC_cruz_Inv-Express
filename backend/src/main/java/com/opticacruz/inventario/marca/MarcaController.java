package com.opticacruz.inventario.marca;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/marcas")
public class MarcaController {

    private final MarcaService marcaService;

    public MarcaController(MarcaService marcaService) {
        this.marcaService = marcaService;
    }

    @GetMapping
    public List<MarcaDTO> listar(@RequestParam(name = "ambito", required = false) String ambito) {
        return marcaService.listar(ambito);
    }

    @GetMapping("/similares")
    public List<MarcaDTO> buscarSimilares(
            @RequestParam(name = "q") String query,
            @RequestParam(name = "limit", required = false) Integer limit
    ) {
        return marcaService.buscarSimilares(query, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MarcaDTO crear(@Valid @RequestBody MarcaRequest request) {
        return marcaService.crear(request);
    }

    @PutMapping("/{id}")
    public MarcaDTO actualizar(@PathVariable Long id, @Valid @RequestBody MarcaRequest request) {
        return marcaService.actualizar(id, request);
    }
}
