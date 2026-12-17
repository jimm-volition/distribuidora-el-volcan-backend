package gaselvolcan.contacto.dto;

import gaselvolcan.contacto.model.EstadoMensaje;
import jakarta.validation.constraints.NotNull;
public record EstadoMensajeRequest(@NotNull EstadoMensaje estado) {}
