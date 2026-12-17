package gaselvolcan.contacto.controller;

import gaselvolcan.contacto.dto.*;
import gaselvolcan.contacto.service.MensajeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/contactos")
@Tag(name="Contacto")
public class MensajeController {
    private final MensajeService servicio;
    public MensajeController(MensajeService servicio) { this.servicio = servicio; }
    @PostMapping
    @Operation(summary="Enviar un mensaje a la distribuidora (público)")
    public ResponseEntity<MensajeResponse> crear(@Valid @RequestBody MensajeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(req));
    }
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary="Listar mensajes, del más nuevo al más antiguo")
    public List<MensajeResponse> listar() { return servicio.listar(); }
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public MensajeResponse buscar(@PathVariable Long id) { return servicio.buscar(id); }
    @PutMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary="Marcar como NUEVO, LEIDO o RESPONDIDO")
    public MensajeResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoMensajeRequest req) {
        return servicio.cambiarEstado(id, req.estado());
    }
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(id); return ResponseEntity.noContent().build();
    }
}
