package com.opticacruz.inventario.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate limiter ligero en memoria para proteger:
 * - POST /api/auth/login (fuerza bruta: 10 intentos / 5 min por IP)
 * - POST /api/armazones/voz (cuota Gemini API: 30 peticiones / min por IP)
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int LOGIN_MAX_REQUESTS = 10;
    private static final long LOGIN_WINDOW_MS = 5 * 60 * 1000L;

    private static final int VOICE_MAX_REQUESTS = 30;
    private static final long VOICE_WINDOW_MS = 60 * 1000L;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        if ("/api/auth/login".equals(path)) {
            if (!tryAcquire("login:" + resolveClientIp(request), LOGIN_MAX_REQUESTS, LOGIN_WINDOW_MS)) {
                writeTooManyRequests(response, path, "Demasiados intentos de inicio de sesión. Espera unos minutos.");
                return;
            }
        } else if ("/api/armazones/voz".equals(path)) {
            if (!tryAcquire("voz:" + resolveClientIp(request), VOICE_MAX_REQUESTS, VOICE_WINDOW_MS)) {
                writeTooManyRequests(response, path, "Demasiadas consultas de voz en un minuto. Intenta en unos segundos.");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean tryAcquire(String key, int maxRequests, long windowMs) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > windowMs) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void writeTooManyRequests(HttpServletResponse response, String path, String detail) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String body = """
                {"type":"about:blank","title":"Límite de solicitudes excedido","status":429,"detail":"%s","instance":"%s","codigo":"RATE_LIMIT_EXCEDIDO"}
                """.formatted(detail, path);
        response.getWriter().write(body);
    }
}
