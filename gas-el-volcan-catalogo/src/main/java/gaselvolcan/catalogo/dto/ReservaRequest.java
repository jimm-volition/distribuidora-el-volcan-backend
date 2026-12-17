package gaselvolcan.catalogo.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record ReservaRequest(
    @NotBlank @Size(max=36) String referencia,
    @NotEmpty List<@Valid Item> items
) {
    public record Item(@NotBlank String codigo, @NotNull @Min(1) Integer cantidad) {}
}
