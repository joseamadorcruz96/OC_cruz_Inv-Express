package com.opticacruz.inventario.marca;

import com.opticacruz.inventario.config.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class MarcaService {

    private static final int DEFAULT_SIMILAR_LIMIT = 8;
    private static final int MAX_SIMILAR_LIMIT = 20;

    private final MarcaRepository marcaRepository;

    public MarcaService(MarcaRepository marcaRepository) {
        this.marcaRepository = marcaRepository;
    }

    @Transactional(readOnly = true)
    public List<MarcaDTO> listar(String ambito) {
        List<Marca> marcas;
        if (ambito == null || ambito.isBlank()) {
            marcas = marcaRepository.findByActivoTrueOrderByNombreAsc();
        } else {
            marcas = switch (ambito.trim().toUpperCase(Locale.ROOT)) {
                case "ARMAZONES" -> marcaRepository.findByActivoTrueAndAplicaArmazonesTrueOrderByNombreAsc();
                case "CRISTALES" -> marcaRepository.findByActivoTrueAndAplicaCristalesTrueOrderByNombreAsc();
                case "SOL" -> marcaRepository.findByActivoTrueAndAplicaSolTrueOrderByNombreAsc();
                default -> throw ApiException.badRequest(
                        "AMBITO_INVALIDO",
                        "Ámbito de marcas inválido: " + ambito + ". Usa ARMAZONES, CRISTALES o SOL."
                );
            };
        }
        return marcas.stream().map(MarcaDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<MarcaDTO> buscarSimilares(String query, Integer limitParam) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        int limit = normalizeLimit(limitParam, DEFAULT_SIMILAR_LIMIT, MAX_SIMILAR_LIMIT);
        return marcaRepository.findSimilares(query.trim(), limit)
                .stream()
                .map(MarcaDTO::fromEntity)
                .toList();
    }

    @Transactional
    public MarcaDTO crear(MarcaRequest request) {
        String nombre = normalizeNombre(request.nombre());
        Optional<Marca> existente = marcaRepository.findByClaveNormalizada(nombre);
        if (existente.isPresent()) {
            Marca marcaExistente = existente.get();
            if (Boolean.TRUE.equals(marcaExistente.getActivo())) {
                throw ApiException.duplicateMarca(marcaExistente.getNombre());
            }
            // Reactivar marca previamente archivada actualizando sus atributos
            marcaExistente.setNombre(nombre);
            applyFlags(marcaExistente, request);
            marcaExistente.setActivo(true);
            return MarcaDTO.fromEntity(marcaRepository.save(marcaExistente));
        }

        boolean aplicaCristales = Boolean.TRUE.equals(request.aplicaCristales());
        boolean aplicaSol = Boolean.TRUE.equals(request.aplicaSol());
        boolean aplicaArmazones = request.aplicaArmazones() != null
                ? request.aplicaArmazones()
                : (!aplicaCristales && !aplicaSol);

        Marca nueva = new Marca(nombre, aplicaArmazones, aplicaCristales, aplicaSol);
        return MarcaDTO.fromEntity(marcaRepository.save(nueva));
    }

    @Transactional
    public MarcaDTO actualizar(Long id, MarcaRequest request) {
        Marca existing = marcaRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> ApiException.notFound("No se encontró la marca activa con id " + id + "."));

        String nombre = normalizeNombre(request.nombre());
        Optional<Marca> conflict = marcaRepository.findByClaveNormalizada(nombre);
        if (conflict.isPresent() && !conflict.get().getId().equals(id)) {
            throw ApiException.duplicateMarca(conflict.get().getNombre());
        }

        existing.setNombre(nombre);
        applyFlags(existing, request);
        return MarcaDTO.fromEntity(marcaRepository.saveAndFlush(existing));
    }

    @Transactional
    public Marca resolverParaArmazon(Long marcaId, String marcaNombre) {
        if (marcaId != null) {
            Marca marca = marcaRepository.findByIdAndActivoTrue(marcaId)
                    .orElseThrow(() -> ApiException.notFound("No se encontró la marca activa con id " + marcaId + "."));
            if (!Boolean.TRUE.equals(marca.getAplicaArmazones())) {
                marca.setAplicaArmazones(true);
                marca = marcaRepository.save(marca);
            }
            return marca;
        }

        if (marcaNombre == null || marcaNombre.isBlank()) {
            throw ApiException.badRequest("MARCA_REQUERIDA", "Debes seleccionar o indicar una marca.");
        }

        String nombreLimpio = normalizeNombre(marcaNombre);
        Optional<Marca> existente = marcaRepository.findByClaveNormalizada(nombreLimpio);
        if (existente.isPresent()) {
            Marca marca = existente.get();
            if (!Boolean.TRUE.equals(marca.getActivo()) || !Boolean.TRUE.equals(marca.getAplicaArmazones())) {
                marca.setActivo(true);
                marca.setAplicaArmazones(true);
                return marcaRepository.save(marca);
            }
            return marca;
        }

        return marcaRepository.save(new Marca(nombreLimpio, true, false, false));
    }

    @Transactional(readOnly = true)
    public Marca resolverOpcionalParaCristal(Long marcaId) {
        if (marcaId == null) {
            return null;
        }
        return marcaRepository.findByIdAndActivoTrue(marcaId)
                .orElseThrow(() -> ApiException.notFound("No se encontró la marca activa con id " + marcaId + "."));
    }

    private void applyFlags(Marca marca, MarcaRequest request) {
        if (request.aplicaArmazones() != null) {
            marca.setAplicaArmazones(request.aplicaArmazones());
        }
        if (request.aplicaCristales() != null) {
            marca.setAplicaCristales(request.aplicaCristales());
        }
        if (request.aplicaSol() != null) {
            marca.setAplicaSol(request.aplicaSol());
        }
    }

    private String normalizeNombre(String nombre) {
        if (nombre == null) {
            throw ApiException.badRequest("MARCA_REQUERIDA", "El nombre de la marca es obligatorio.");
        }
        String clean = nombre.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) {
            throw ApiException.badRequest("MARCA_REQUERIDA", "El nombre de la marca es obligatorio.");
        }
        return clean;
    }

    private int normalizeLimit(Integer value, int defaultLimit, int maxLimit) {
        if (value == null || value <= 0) {
            return defaultLimit;
        }
        return Math.min(value, maxLimit);
    }
}
