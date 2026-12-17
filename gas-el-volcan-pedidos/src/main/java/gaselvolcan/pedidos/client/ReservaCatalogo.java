package gaselvolcan.pedidos.client;

import java.math.BigDecimal;
import java.util.List;

/** Contrato propio de Pedidos con la respuesta de Catalogo (no se comparten clases entre servicios). */
public record ReservaCatalogo(String referencia, List<Item> items) {
    public record Item(String codigo, String nombre, Integer cantidad,
        BigDecimal precioResidencial, BigDecimal precioComercial) {}
}
