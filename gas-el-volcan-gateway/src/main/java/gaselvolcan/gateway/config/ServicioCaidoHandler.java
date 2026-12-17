package gaselvolcan.gateway.config;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

/** Si un microservicio esta caido, responde 503 con el mismo formato de error que los demas servicios. */
@RestControllerAdvice
public class ServicioCaidoHandler {
    private static final Logger log = LoggerFactory.getLogger(ServicioCaidoHandler.class);

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> caido(ResourceAccessException e, HttpServletRequest req) {
        log.warn("Sin respuesta para {}: {}", req.getRequestURI(), e.getMessage());
        return ResponseEntity.status(503).body(Map.of(
            "timestamp", LocalDateTime.now().toString(), "status", 503, "error", "Service Unavailable",
            "mensaje", "El servicio no está disponible en este momento. Intenta nuevamente en unos minutos.",
            "ruta", req.getRequestURI(), "detalles", Map.of()));
    }
}
