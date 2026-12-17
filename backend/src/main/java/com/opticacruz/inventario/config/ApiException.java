package com.opticacruz.inventario.config;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;
    private final String titulo;

    public ApiException(HttpStatus status, String codigo, String titulo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
        this.titulo = titulo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getTitulo() {
        return titulo;
    }

    public static ApiException notFound(String mensaje) {
        return new ApiException(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", "Recurso no encontrado", mensaje);
    }

    public static ApiException stockInsuficiente(int stockActual, int delta) {
        return new ApiException(
                HttpStatus.CONFLICT,
                "STOCK_INSUFICIENTE",
                "Stock insuficiente",
                "No se puede aplicar delta " + delta + "; el stock actual es " + stockActual + "."
        );
    }

    public static ApiException duplicateArmazon(String marca, String codigoModelo, String variante) {
        String detalleVariante = (variante == null || variante.isBlank()) ? "sin variante" : variante;
        return new ApiException(
                HttpStatus.CONFLICT,
                "ARMAZON_DUPLICADO",
                "Armazón duplicado",
                "Ya existe un armazón activo para " + marca + " " + codigoModelo + " (" + detalleVariante + ")."
        );
    }

    public static ApiException duplicateArmazon(String marca, String codigoModelo, String variante, String ubicacion) {
        String detalleVariante = (variante == null || variante.isBlank()) ? "sin variante" : variante;
        return new ApiException(
                HttpStatus.CONFLICT,
                "ARMAZON_DUPLICADO",
                "Armazón duplicado",
                "Ya existe un armazón activo en " + ubicacion + " para " + marca + " " + codigoModelo + " (" + detalleVariante + ")."
        );
    }

    public static ApiException duplicateMarca(String nombreExistente) {
        return new ApiException(
                HttpStatus.CONFLICT,
                "MARCA_DUPLICADA",
                "Marca duplicada",
                "Ya existe una marca equivalente registrada: \"" + nombreExistente + "\"."
        );
    }

    public static ApiException duplicateCristal() {
        return new ApiException(
                HttpStatus.CONFLICT,
                "CRISTAL_DUPLICADO",
                "Cristal duplicado",
                "Ya existe un cristal activo con la misma graduación, material, índice, base, tratamientos y diámetro."
        );
    }

    public static ApiException badRequest(String codigo, String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, codigo, "Solicitud inválida", mensaje);
    }

    public static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS", "Credenciales inválidas",
                "Usuario o contraseña incorrectos.");
    }

    public static ApiException geminiUnavailable(HttpStatus status, String codigo, String mensaje) {
        return new ApiException(status, codigo, "Servicio de voz no disponible", mensaje);
    }
}
