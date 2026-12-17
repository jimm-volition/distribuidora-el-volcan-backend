package gaselvolcan.catalogo.dto;

import java.math.BigDecimal;
import java.util.List;

/** Datos vigentes de cada producto al reservar, para que Pedidos congele nombre y precio en la boleta. */
public record ReservaResponse(String referencia, List<Item> items) {
    public record Item(String codigo, String nombre, Integer cantidad,
        BigDecimal precioResidencial, BigDecimal precioComercial) {}
}
