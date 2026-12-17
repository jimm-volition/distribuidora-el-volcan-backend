package gaselvolcan.contacto.dto;

import gaselvolcan.contacto.model.*;
import java.time.LocalDateTime;

public record MensajeResponse(Long id, String nombre, String correo, Asunto asunto,
    String mensaje, EstadoMensaje estado, LocalDateTime fecha) {}
