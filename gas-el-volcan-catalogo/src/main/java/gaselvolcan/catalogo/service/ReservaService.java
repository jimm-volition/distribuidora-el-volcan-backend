package gaselvolcan.catalogo.service;

import gaselvolcan.catalogo.dto.ReservaRequest;
import gaselvolcan.catalogo.dto.ReservaResponse;
import gaselvolcan.catalogo.exception.ConflictoNegocioException;
import gaselvolcan.catalogo.exception.RecursoNoEncontradoException;
import gaselvolcan.catalogo.model.*;
import gaselvolcan.catalogo.repository.ProductoRepository;
import gaselvolcan.catalogo.repository.ReservaStockRepository;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Descuenta y devuelve stock por pedidos. Lo usa el microservicio Pedidos por REST. */
@Service
public class ReservaService {
    private final ReservaStockRepository reservas;
    private final ProductoRepository productos;
    public ReservaService(ReservaStockRepository reservas, ProductoRepository productos) {
        this.reservas = reservas; this.productos = productos;
    }

    /** Todo o nada: si falta stock de un producto, la transaccion se revierte completa. */
    @Transactional
    public ReservaResponse reservar(ReservaRequest req) {
        if (reservas.existsByReferencia(req.referencia()))
            throw new ConflictoNegocioException("La referencia de reserva ya fue usada");
        // Agrupa codigos repetidos y los ordena: bloquear siempre en el mismo orden
        // evita interbloqueos entre pedidos simultaneos.
        SortedMap<String, Integer> unidades = new TreeMap<>();
        req.items().forEach(i -> unidades.merge(i.codigo().trim().toUpperCase(Locale.ROOT), i.cantidad(), Math::addExact));

        ReservaStock reserva = new ReservaStock(req.referencia(), EstadoReserva.ACTIVA);
        unidades.forEach((codigo, cantidad) -> reserva.getItems().add(new ItemReserva(codigo, cantidad)));
        reservas.saveAndFlush(reserva);

        List<ReservaResponse.Item> items = new ArrayList<>();
        unidades.forEach((codigo, cantidad) -> {
            Producto p = productos.bloquearPorCodigo(codigo).orElseThrow(() ->
                new RecursoNoEncontradoException("Producto no disponible: " + codigo));
            if (p.getStock() < cantidad) throw new ConflictoNegocioException(
                "Stock insuficiente para " + codigo + ". Disponible: " + p.getStock());
            p.setStock(p.getStock() - cantidad);
            items.add(new ReservaResponse.Item(codigo, p.getNombre(), cantidad,
                p.getPrecioResidencial(), p.getPrecioComercial()));
        });
        return new ReservaResponse(req.referencia(), items);
    }

    /**
     * Devuelve el stock. Es idempotente: repetir la llamada no lo devuelve dos veces.
     * Si la referencia no existe, la deja marcada como LIBERADA para que una reserva
     * que llegue atrasada (despues de un timeout) sea rechazada.
     */
    @Transactional
    public void liberar(String referencia) {
        Optional<ReservaStock> encontrada = reservas.bloquearPorReferencia(referencia);
        if (encontrada.isEmpty()) {
            reservas.saveAndFlush(new ReservaStock(referencia, EstadoReserva.LIBERADA));
            return;
        }
        ReservaStock reserva = encontrada.get();
        if (reserva.getEstado() == EstadoReserva.LIBERADA) return;
        reserva.getItems().stream().sorted(Comparator.comparing(ItemReserva::getCodigo)).forEach(i -> {
            // Incluye desactivados: el producto pudo salir del catalogo despues de la venta.
            Producto p = productos.bloquearIncluyendoInactivos(i.getCodigo()).orElseThrow(() ->
                new ConflictoNegocioException("Producto inexistente al liberar: " + i.getCodigo()));
            p.setStock(Math.addExact(p.getStock(), i.getCantidad()));
        });
        reserva.setEstado(EstadoReserva.LIBERADA);
    }
}
