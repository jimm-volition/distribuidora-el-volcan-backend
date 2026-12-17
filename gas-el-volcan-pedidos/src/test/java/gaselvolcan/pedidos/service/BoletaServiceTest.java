package gaselvolcan.pedidos.service;

import gaselvolcan.pedidos.client.*;
import gaselvolcan.pedidos.dto.*;
import gaselvolcan.pedidos.exception.*;
import gaselvolcan.pedidos.model.*;
import gaselvolcan.pedidos.repository.BoletaRepository;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BoletaServiceTest {
    @Mock BoletaRepository boletas;
    @Mock CatalogoClient catalogo;
    @InjectMocks BoletaService servicio;

    private void catalogoReserva(int cantidad) {
        when(catalogo.reservar(anyString(), eq(Map.of("CL002", cantidad)))).thenAnswer(i ->
            new ReservaCatalogo(i.getArgument(0), List.of(new ReservaCatalogo.Item("CL002", "Cilindro GLP 11 kg",
                cantidad, new BigDecimal("12000"), new BigDecimal("11000")))));
    }
    private CrearBoletaRequest pedido(TipoPrecio tipo, int... cantidades) {
        return new CrearBoletaRequest("Ana", "Las Rosas 123", "Chillán", "+56912345678", " Portón rojo ",
            FormaPago.EFECTIVO, tipo,
            Arrays.stream(cantidades).mapToObj(c -> new CrearBoletaRequest.ItemPedidoRequest("cl002", c)).toList());
    }
    private UsernamePasswordAuthenticationToken cliente() {
        return new UsernamePasswordAuthenticationToken("ana@example.com", null,
            List.of(new SimpleGrantedAuthority("ROLE_CLIENTE")));
    }
    private Boleta recibida() {
        Boleta b = new Boleta();
        b.setReferenciaReserva("ref-1");
        b.setClienteCorreo("ana@example.com");
        return b;
    }

    @Test void calculaTotalResidencialConLosPreciosDeCatalogo() {
        catalogoReserva(3);
        when(boletas.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        var r = servicio.crear(pedido(TipoPrecio.RESIDENCIAL, 2, 1), cliente()); // agrupa repetidos
        assertEquals(new BigDecimal("36000"), r.total());
        assertEquals("ana@example.com", r.clienteCorreo());
        assertEquals("+56912345678", r.telefono());
        assertEquals("Portón rojo", r.indicaciones());
        assertEquals(FormaPago.EFECTIVO, r.formaPago());
        assertEquals(new BigDecimal("12000"), r.detalles().get(0).precioUnitario());
        verify(catalogo, never()).liberar(any());
    }
    @Test void usaPrecioComercial() {
        catalogoReserva(2);
        when(boletas.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals(new BigDecimal("22000"), servicio.crear(pedido(TipoPrecio.COMERCIAL, 2), cliente()).total());
    }
    @Test void sinStockNoGuardaBoletaNiLibera() {
        when(catalogo.reservar(anyString(), anyMap())).thenThrow(new ConflictoNegocioException("Stock insuficiente"));
        assertThrows(ConflictoNegocioException.class, () -> servicio.crear(pedido(TipoPrecio.RESIDENCIAL, 2), cliente()));
        verify(boletas, never()).saveAndFlush(any());
        verify(catalogo, never()).liberar(any());
    }
    @Test void siFallaLaBoletaDevuelveElStockReservado() {
        catalogoReserva(2);
        when(boletas.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("falla la base"));
        assertThrows(DataIntegrityViolationException.class,
            () -> servicio.crear(pedido(TipoPrecio.RESIDENCIAL, 2), cliente()));
        ArgumentCaptor<String> referencia = ArgumentCaptor.forClass(String.class);
        verify(catalogo).reservar(referencia.capture(), anyMap());
        verify(catalogo).liberar(referencia.getValue());
    }
    @Test void siCatalogoNoRespondeLiberaYConservaElErrorOriginal() {
        var caido = new ServicioNoDisponibleException("sin catálogo", null);
        when(catalogo.reservar(anyString(), anyMap())).thenThrow(caido);
        doThrow(new ServicioNoDisponibleException("tampoco libera", null)).when(catalogo).liberar(anyString());
        assertSame(caido, assertThrows(ServicioNoDisponibleException.class,
            () -> servicio.crear(pedido(TipoPrecio.RESIDENCIAL, 2), cliente())));
        verify(boletas, never()).saveAndFlush(any());
    }
    @Test void alCancelarPideDevolverElStock() {
        when(boletas.bloquearPorId(1L)).thenReturn(Optional.of(recibida()));
        var r = servicio.cambiarEstado(1L, new EstadoBoletaRequest(EstadoBoleta.CANCELADA));
        assertEquals(EstadoBoleta.CANCELADA, r.estado());
        verify(catalogo).liberar("ref-1");
    }
    @Test void avanzarEstadoNoTocaElStock() {
        when(boletas.bloquearPorId(1L)).thenReturn(Optional.of(recibida()));
        servicio.cambiarEstado(1L, new EstadoBoletaRequest(EstadoBoleta.EN_PREPARACION));
        verifyNoInteractions(catalogo);
    }
    @Test void bloqueaAccesoABoletaAjena() {
        Boleta ajena = new Boleta();
        ajena.setClienteCorreo("otra@example.com");
        when(boletas.findById(5L)).thenReturn(Optional.of(ajena));
        assertThrows(AccessDeniedException.class, () -> servicio.buscar(5L, cliente()));
    }
}
