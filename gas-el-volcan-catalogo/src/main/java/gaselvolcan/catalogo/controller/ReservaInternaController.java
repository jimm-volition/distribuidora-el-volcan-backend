package gaselvolcan.catalogo.controller;

import gaselvolcan.catalogo.dto.ReservaRequest;
import gaselvolcan.catalogo.dto.ReservaResponse;
import gaselvolcan.catalogo.service.ReservaService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Solo para otros microservicios: exige X-Clave-Interna y el gateway no publica /internal. */
@Hidden
@RestController
@RequestMapping("/internal/v1/reservas")
public class ReservaInternaController {
    private final ReservaService servicio;
    public ReservaInternaController(ReservaService servicio) { this.servicio = servicio; }
    @PostMapping
    public ResponseEntity<ReservaResponse> reservar(@Valid @RequestBody ReservaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.reservar(req));
    }
    @PostMapping("/{referencia}/liberar")
    public ResponseEntity<Void> liberar(@PathVariable String referencia) {
        servicio.liberar(referencia);
        return ResponseEntity.noContent().build();
    }
}
