package com.opticacruz.inventario.auth;

import com.opticacruz.inventario.config.ApiException;
import com.opticacruz.inventario.config.AppProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class OperatorAuthService {

    private static final Logger log = LoggerFactory.getLogger(OperatorAuthService.class);

    private final AppProperties appProperties;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Map<String, OperatorAccount> accounts = new HashMap<>();

    public OperatorAuthService(
            AppProperties appProperties,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.appProperties = appProperties;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostConstruct
    void init() {
        var ops = appProperties.operators();
        if (ops == null) {
            throw new IllegalStateException("No se configuraron operadores (ADMIN_USER / OPERATOR_USER).");
        }

        registerAccount(ops.adminUser(), ops.adminPasswordHash(), "ADMIN");
        registerAccount(ops.operatorUser(), ops.operatorPasswordHash(), "OPERATOR");

        if (accounts.isEmpty()) {
            throw new IllegalStateException(
                    "Debe configurar al menos un operador válido con hash BCrypt mediante variables de entorno."
            );
        }
        log.info("Autenticación inicializada con {} operador(es) configurados.", accounts.size());
    }

    private void registerAccount(String username, String bcryptHash, String rol) {
        if (username == null || username.isBlank()) {
            return;
        }
        if (bcryptHash == null || !isBcryptFormat(bcryptHash)) {
            throw new IllegalStateException(
                    "La contraseña del usuario '" + username + "' debe entregarse como hash BCrypt válido ($2a$/$2b$/$2y$)."
            );
        }
        accounts.put(username.trim().toLowerCase(), new OperatorAccount(username.trim(), bcryptHash.trim(), rol));
    }

    private boolean isBcryptFormat(String hash) {
        String trimmed = hash.trim();
        return trimmed.length() >= 59
                && (trimmed.startsWith("$2a$") || trimmed.startsWith("$2b$") || trimmed.startsWith("$2y$"));
    }

    public LoginResponse login(LoginRequest request) {
        String normalizedUser = request.username().trim().toLowerCase();
        OperatorAccount account = accounts.get(normalizedUser);
        if (account == null || !passwordEncoder.matches(request.password(), account.passwordHash())) {
            throw ApiException.invalidCredentials();
        }

        JwtService.IssuedToken issued = jwtService.generateToken(account.username(), account.rol());
        return new LoginResponse(
                issued.token(),
                "Bearer",
                account.username(),
                account.rol(),
                issued.expiresAt()
        );
    }

    private record OperatorAccount(String username, String passwordHash, String rol) {}
}
