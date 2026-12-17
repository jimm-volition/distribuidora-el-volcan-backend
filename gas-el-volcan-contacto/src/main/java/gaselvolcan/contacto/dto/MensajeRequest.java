package gaselvolcan.contacto.dto;

import gaselvolcan.contacto.model.Asunto;
import jakarta.validation.constraints.*;

public record MensajeRequest(
    @NotBlank @Size(max=80) String nombre,
    @NotBlank @Email @Size(max=200) String correo,
    @NotNull Asunto asunto,
    @NotBlank @Size(min=10, max=1000) String mensaje
) {}
