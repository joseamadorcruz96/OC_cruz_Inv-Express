package com.opticacruz.inventario.voz;

import com.opticacruz.inventario.armazon.ArmazonDTO;
import com.opticacruz.inventario.armazon.ArmazonRequest;
import com.opticacruz.inventario.armazon.ArmazonService;
import com.opticacruz.inventario.armazon.OrigenMovimiento;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class VozService {

    private static final Locale LOCALE_CL = Locale.forLanguageTag("es-CL");

    private final GeminiVoiceParser geminiVoiceParser;
    private final ArmazonService armazonService;

    public VozService(GeminiVoiceParser geminiVoiceParser, ArmazonService armazonService) {
        this.geminiVoiceParser = geminiVoiceParser;
        this.armazonService = armazonService;
    }

    public VozResponse procesarComando(String textoDictado, boolean ejecutar, String usuario) {
        String textoLimpio = textoDictado.trim();
        VozIntentDTO intent = geminiVoiceParser.interpretar(textoLimpio);

        if (intent == null || intent.accion() == null || intent.accion() == AccionVoz.DESCONOCIDA) {
            return new VozResponse(
                    false,
                    false,
                    AccionVoz.DESCONOCIDA,
                    "No logré identificar una acción de inventario. Intenta indicar marca, modelo y qué deseas hacer.",
                    intent,
                    null,
                    List.of()
            );
        }

        String searchQuery = buildSearchQuery(intent);
        List<ArmazonDTO> candidatos = searchQuery.isBlank()
                ? List.of()
                : armazonService.buscar(searchQuery, 3);
        ArmazonDTO mejorCoincidencia = candidatos.isEmpty() ? null : candidatos.get(0);

        return switch (intent.accion()) {
            case CONSULTAR -> manejarConsulta(intent, mejorCoincidencia, candidatos, searchQuery);
            case SUMAR -> manejarAjusteStock(intent, intent.cantidadEfectiva(), mejorCoincidencia, candidatos, searchQuery, ejecutar, usuario, textoLimpio);
            case RESTAR -> manejarAjusteStock(intent, -intent.cantidadEfectiva(), mejorCoincidencia, candidatos, searchQuery, ejecutar, usuario, textoLimpio);
            case CREAR -> manejarCreacion(intent, mejorCoincidencia, candidatos, ejecutar, usuario, textoLimpio);
            case DESCONOCIDA -> new VozResponse(false, false, AccionVoz.DESCONOCIDA,
                    "No se reconoció el comando.", intent, null, List.of());
        };
    }

    private VozResponse manejarConsulta(
            VozIntentDTO intent,
            ArmazonDTO mejor,
            List<ArmazonDTO> candidatos,
            String query
    ) {
        if (mejor == null) {
            return new VozResponse(
                    true,
                    false,
                    AccionVoz.CONSULTAR,
                    "No se encontraron armazones que coincidan con \"" + query + "\".",
                    intent,
                    null,
                    List.of()
            );
        }

        String mensaje = String.format(
                "%s — Precio: %s | Stock actual: %d unidad(es).",
                etiqueta(mejor),
                formatoClp(mejor.precio()),
                mejor.stock()
        );
        return new VozResponse(true, false, AccionVoz.CONSULTAR, mensaje, intent, mejor, candidatos);
    }

    private VozResponse manejarAjusteStock(
            VozIntentDTO intent,
            int delta,
            ArmazonDTO mejor,
            List<ArmazonDTO> candidatos,
            String query,
            boolean ejecutar,
            String usuario,
            String textoOriginal
    ) {
        if (mejor == null) {
            return new VozResponse(
                    false,
                    false,
                    intent.accion(),
                    "No encontré ningún armazón coincidente con \"" + query + "\". Verifica el modelo o créalo primero.",
                    intent,
                    null,
                    List.of()
            );
        }

        int stockProyectado = mejor.stock() + delta;
        if (stockProyectado < 0) {
            return new VozResponse(
                    false,
                    false,
                    intent.accion(),
                    String.format(
                            "Stock insuficiente para %s: hay %d unidad(es) y se intentó descontar %d.",
                            etiqueta(mejor),
                            mejor.stock(),
                            Math.abs(delta)
                    ),
                    intent,
                    mejor,
                    candidatos
            );
        }

        if (!ejecutar) {
            String verbo = delta > 0 ? "Sumar" : "Descontar";
            String mensaje = String.format(
                    "¿%s %d unidad(es) a %s? Stock actual: %d → quedaría en %d.",
                    verbo,
                    Math.abs(delta),
                    etiqueta(mejor),
                    mejor.stock(),
                    stockProyectado
            );
            return new VozResponse(false, true, intent.accion(), mensaje, intent, mejor, candidatos);
        }

        String nota = "Voz: " + truncate(textoOriginal, 180);
        ArmazonDTO actualizado = armazonService.ajustarStock(
                mejor.id(),
                delta,
                usuario,
                OrigenMovimiento.VOZ,
                nota
        );
        String accionPasado = delta > 0 ? "Se sumaron" : "Se descontaron";
        String mensaje = String.format(
                "%s %d unidad(es) en %s. Nuevo stock: %d.",
                accionPasado,
                Math.abs(delta),
                etiqueta(actualizado),
                actualizado.stock()
        );
        return new VozResponse(true, false, intent.accion(), mensaje, intent, actualizado, candidatos);
    }

    private VozResponse manejarCreacion(
            VozIntentDTO intent,
            ArmazonDTO mejor,
            List<ArmazonDTO> candidatos,
            boolean ejecutar,
            String usuario,
            String textoOriginal
    ) {
        boolean faltanDatos = isBlank(intent.marca()) || isBlank(intent.codigoModelo()) || intent.precio() == null;
        if (faltanDatos) {
            String mensaje = "Faltan datos para crear el armazón (marca, código de modelo y precio). "
                    + "Completa los campos en el formulario para confirmar.";
            return new VozResponse(false, true, AccionVoz.CREAR, mensaje, intent, mejor, candidatos);
        }

        if (!ejecutar) {
            String varianteTxt = isBlank(intent.variante()) ? "" : " (" + intent.variante() + ")";
            String mensaje = String.format(
                    "¿Crear %s %s%s a %s con stock inicial %d?",
                    intent.marca(),
                    intent.codigoModelo(),
                    varianteTxt,
                    formatoClp(intent.precio()),
                    intent.cantidadEfectiva()
            );
            return new VozResponse(false, true, AccionVoz.CREAR, mensaje, intent, mejor, candidatos);
        }

        ArmazonRequest request = new ArmazonRequest(
                null,
                intent.marca(),
                intent.codigoModelo(),
                intent.variante(),
                intent.precio(),
                0L,
                intent.cantidadEfectiva(),
                null,
                null,
                null,
                intent.proveedor(),
                null
        );
        ArmazonDTO creado = armazonService.crear(
                request,
                usuario,
                OrigenMovimiento.VOZ,
                "Voz: " + truncate(textoOriginal, 180)
        );
        String mensaje = String.format(
                "Armazón creado: %s a %s (stock %d).",
                etiqueta(creado),
                formatoClp(creado.precio()),
                creado.stock()
        );
        return new VozResponse(true, false, AccionVoz.CREAR, mensaje, intent, creado, List.of(creado));
    }

    private String buildSearchQuery(VozIntentDTO intent) {
        return Stream.of(intent.marca(), intent.codigoModelo(), intent.variante())
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining(" "));
    }

    private String etiqueta(ArmazonDTO a) {
        if (a.variante() == null || a.variante().isBlank()) {
            return a.marca() + " " + a.codigoModelo();
        }
        return a.marca() + " " + a.codigoModelo() + " (" + a.variante() + ")";
    }

    private String formatoClp(long monto) {
        return "$" + NumberFormat.getIntegerInstance(LOCALE_CL).format(monto);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String truncate(String s, int maxLen) {
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
