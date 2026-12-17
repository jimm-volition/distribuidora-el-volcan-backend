package gaselvolcan.pedidos.service;

import gaselvolcan.pedidos.client.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import gaselvolcan.pedidos.dto.*;
import gaselvolcan.pedidos.exception.*;
import gaselvolcan.pedidos.model.*;
import gaselvolcan.pedidos.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service
public class BoletaService {
    private static final Logger log = LoggerFactory.getLogger(BoletaService.class);
    private final BoletaRepository boletas;
    private final CatalogoClient catalogo;
    public BoletaService(BoletaRepository boletas, CatalogoClient catalogo) {
        this.boletas = boletas; this.catalogo = catalogo;
    }

    /**
     * Pedido repartido en dos servicios (saga): 1) Catalogo descuenta stock, 2) Pedidos guarda la boleta.
     * No hay una transaccion comun a las dos bases, asi que si falla el paso 2 se compensa el paso 1.
     */
    public BoletaResponse crear(CrearBoletaRequest req, Authentication usuario) {
        if (usuario == null || usuario.getName() == null || usuario.getName().isBlank())
            throw new AccessDeniedException("Se requiere una sesión válida");
        SortedMap<String, Integer> unidades = new TreeMap<>();
        for (CrearBoletaRequest.ItemPedidoRequest item : req.detalles()) {
            unidades.merge(item.codigoProducto().trim().toUpperCase(Locale.ROOT), item.cantidad(), Math::addExact);
        }
        String referencia = UUID.randomUUID().toString();
        ReservaCatalogo reserva;
        try {
            reserva = catalogo.reservar(referencia, unidades);
        } catch (ServicioNoDisponibleException e) {
            // Sin respuesta no se sabe si alcanzo a descontar: se libera por si acaso.
            compensar(referencia);
            throw e;
        }
        try {
            return respuesta(boletas.saveAndFlush(armarBoleta(req, usuario.getName(), referencia, reserva)));
        } catch (RuntimeException e) {
            compensar(referencia);
            throw e;
        }
    }

    private Boleta armarBoleta(CrearBoletaRequest req, String correo, String referencia, ReservaCatalogo reserva) {
        Boleta boleta = new Boleta();
        boleta.setReferenciaReserva(referencia);
        boleta.setClienteCorreo(correo.toLowerCase(Locale.ROOT));
        boleta.setNombreCliente(req.nombreCliente().trim());
        boleta.setDireccion(req.direccion().trim());
        boleta.setComuna(req.comuna().trim());
        boleta.setTelefono(req.telefono());
        boleta.setIndicaciones(req.indicaciones() == null || req.indicaciones().isBlank() ? null : req.indicaciones().trim());
        boleta.setFormaPago(req.formaPago());
        boleta.setTipoPrecio(req.tipoPrecio());
        BigDecimal total = BigDecimal.ZERO;
        for (ReservaCatalogo.Item item : reserva.items()) {
            BigDecimal precio = req.tipoPrecio() == TipoPrecio.COMERCIAL
                ? item.precioComercial() : item.precioResidencial();
            BigDecimal subtotal = precio.multiply(BigDecimal.valueOf(item.cantidad()));
            DetalleBoleta detalle = new DetalleBoleta();
            detalle.setCodigoProducto(item.codigo());
            detalle.setNombreProducto(item.nombre());
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(precio); // Foto del precio, no cambia con el catálogo
            detalle.setSubtotal(subtotal);
            boleta.agregarDetalle(detalle);
            total = total.add(subtotal);
        }
        boleta.setTotal(total);
        return boleta;
    }

    private void compensar(String referencia) {
        try {
            catalogo.liberar(referencia);
        } catch (RuntimeException e) {
            // El cliente debe ver el error original; este queda registrado para liberarlo a mano.
            log.error("No se pudo liberar la reserva {}: revisar el stock en Catalogo", referencia, e);
        }
    }

    @Transactional(readOnly=true)
    public List<BoletaResponse> listar(Authentication usuario) {
        List<Boleta> lista = esInterno(usuario)
            ? boletas.findAllByOrderByFechaDesc()
            : boletas.findByClienteCorreoIgnoreCaseOrderByFechaDesc(usuario.getName());
        return lista.stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly=true)
    public BoletaResponse buscar(Long id, Authentication usuario) {
        Boleta boleta = boletas.findById(id).orElseThrow(() ->
            new RecursoNoEncontradoException("Boleta no encontrada: " + id));
        if (!esInterno(usuario) && !boleta.getClienteCorreo().equalsIgnoreCase(usuario.getName()))
            throw new AccessDeniedException("No puedes consultar boletas de otro cliente");
        return respuesta(boleta);
    }

    @Transactional
    public BoletaResponse cambiarEstado(Long id, EstadoBoletaRequest req) {
        Boleta boleta = boletas.bloquearPorId(id).orElseThrow(() ->
            new RecursoNoEncontradoException("Boleta no encontrada: " + id));
        EstadoBoleta actual = boleta.getEstado();
        EstadoBoleta nuevo = req.estado();
        if (actual == nuevo) return respuesta(boleta);
        boolean permitido = switch (actual) {
            case RECIBIDA -> nuevo == EstadoBoleta.EN_PREPARACION || nuevo == EstadoBoleta.CANCELADA;
            case EN_PREPARACION -> nuevo == EstadoBoleta.ENTREGADA || nuevo == EstadoBoleta.CANCELADA;
            case ENTREGADA, CANCELADA -> false;
        };
        if (!permitido) throw new ConflictoNegocioException("Transición no permitida: " + actual + " -> " + nuevo);
        boleta.setEstado(nuevo);
        if (nuevo == EstadoBoleta.CANCELADA) {
            // Si Catálogo no responde, la excepción revierte el cambio de estado y se puede reintentar.
            boletas.flush();
            catalogo.liberar(boleta.getReferenciaReserva());
        }
        return respuesta(boleta);
    }

    private boolean esInterno(Authentication usuario) {
        return usuario.getAuthorities().stream().anyMatch(a ->
            a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_VENDEDOR"));
    }
    private BoletaResponse respuesta(Boleta b) {
        var detalles = b.getDetalles().stream().map(d -> new BoletaResponse.DetalleResponse(
            d.getCodigoProducto(), d.getNombreProducto(), d.getCantidad(),
            d.getPrecioUnitario(), d.getSubtotal())).toList();
        return new BoletaResponse(b.getId(), b.getClienteCorreo(), b.getNombreCliente(), b.getDireccion(),
            b.getComuna(), b.getTelefono(), b.getIndicaciones(), b.getFormaPago(), b.getTipoPrecio(), b.getEstado(), b.getFecha(), b.getTotal(), detalles);
    }
}
