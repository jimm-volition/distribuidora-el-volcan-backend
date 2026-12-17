package gaselvolcan.catalogo.service;

import gaselvolcan.catalogo.dto.ReservaRequest;
import gaselvolcan.catalogo.exception.*;
import gaselvolcan.catalogo.model.*;
import gaselvolcan.catalogo.repository.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {
    @Mock ReservaStockRepository reservas;
    @Mock ProductoRepository productos;
    @InjectMocks ReservaService servicio;

    private Producto producto(int stock) {
        Producto p = new Producto();
        p.setCodigo("CL002"); p.setNombre("Cilindro GLP 11 kg");
        p.setPrecioResidencial(new BigDecimal("12000")); p.setPrecioComercial(new BigDecimal("11000"));
        p.setStock(stock);
        return p;
    }
    private ReservaRequest.Item item(String codigo, int cantidad) { return new ReservaRequest.Item(codigo, cantidad); }

    @Test void agrupaCodigosRepetidosYDescuentaStock() {
        Producto p = producto(10);
        when(productos.bloquearPorCodigo("CL002")).thenReturn(Optional.of(p));
        var r = servicio.reservar(new ReservaRequest("ref", List.of(item("CL002", 2), item(" cl002 ", 1))));
        assertEquals(7, p.getStock());
        assertEquals(1, r.items().size());
        assertEquals(3, r.items().get(0).cantidad());
        assertEquals(new BigDecimal("12000"), r.items().get(0).precioResidencial());
    }
    @Test void rechazaStockInsuficiente() {
        Producto p = producto(1);
        when(productos.bloquearPorCodigo("CL002")).thenReturn(Optional.of(p));
        assertThrows(ConflictoNegocioException.class,
            () -> servicio.reservar(new ReservaRequest("ref", List.of(item("CL002", 2)))));
        assertEquals(1, p.getStock());
    }
    @Test void rechazaProductoInexistente() {
        when(productos.bloquearPorCodigo("XX")).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class,
            () -> servicio.reservar(new ReservaRequest("ref", List.of(item("XX", 1)))));
    }
    @Test void rechazaReferenciaYaUsada() {
        when(reservas.existsByReferencia("ref")).thenReturn(true);
        assertThrows(ConflictoNegocioException.class,
            () -> servicio.reservar(new ReservaRequest("ref", List.of(item("CL002", 1)))));
        verifyNoInteractions(productos);
    }
    @Test void liberarDosVecesDevuelveElStockUnaSolaVez() {
        Producto p = producto(8);
        p.setActivo(false); // desactivado despues de la venta
        ReservaStock r = new ReservaStock("ref", EstadoReserva.ACTIVA);
        r.getItems().add(new ItemReserva("CL002", 2));
        when(reservas.bloquearPorReferencia("ref")).thenReturn(Optional.of(r));
        when(productos.bloquearIncluyendoInactivos("CL002")).thenReturn(Optional.of(p));
        servicio.liberar("ref");
        servicio.liberar("ref");
        assertEquals(10, p.getStock());
        assertEquals(EstadoReserva.LIBERADA, r.getEstado());
    }
    @Test void liberarReferenciaDesconocidaLaDejaInutilizable() {
        when(reservas.bloquearPorReferencia("ref")).thenReturn(Optional.empty());
        servicio.liberar("ref");
        ArgumentCaptor<ReservaStock> guardada = ArgumentCaptor.forClass(ReservaStock.class);
        verify(reservas).saveAndFlush(guardada.capture());
        assertEquals(EstadoReserva.LIBERADA, guardada.getValue().getEstado());
        verify(productos, never()).bloquearIncluyendoInactivos(any());
    }
}
