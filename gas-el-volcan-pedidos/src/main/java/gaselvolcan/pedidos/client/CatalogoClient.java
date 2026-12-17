package gaselvolcan.pedidos.client;

import gaselvolcan.pedidos.exception.*;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Comunicacion REST con el microservicio Catalogo, dueno de los productos y del stock. */
@Component
public class CatalogoClient {
    private static final Logger log = LoggerFactory.getLogger(CatalogoClient.class);
    private static final int INTENTOS_LIBERAR = 3;
    private final RestClient http;
    public CatalogoClient(RestClient catalogoRestClient) { this.http = catalogoRestClient; }

    /** Descuenta stock y devuelve nombre y precios vigentes. */
    public ReservaCatalogo reservar(String referencia, Map<String, Integer> unidades) {
        List<Map<String, Object>> items = unidades.entrySet().stream()
            .map(e -> Map.<String, Object>of("codigo", e.getKey(), "cantidad", e.getValue())).toList();
        try {
            ReservaCatalogo r = http.post().uri("/internal/v1/reservas").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("referencia", referencia, "items", items))
                .retrieve().body(ReservaCatalogo.class);
            if (r == null || r.items() == null) throw new RestClientException("Respuesta vacía de Catálogo");
            return r;
        } catch (HttpClientErrorException.NotFound e) {
            throw new RecursoNoEncontradoException(mensaje(e));
        } catch (HttpClientErrorException.Conflict e) {
            throw new ConflictoNegocioException(mensaje(e));
        } catch (RestClientException e) {
            log.warn("Catalogo no pudo reservar {}: {}", referencia, e.getMessage());
            throw noDisponible(e);
        }
    }

    /** Devuelve el stock. Se puede reintentar sin riesgo porque Catalogo lo hace idempotente. */
    public void liberar(String referencia) {
        RestClientException ultimo = null;
        for (int i = 1; i <= INTENTOS_LIBERAR; i++) {
            try {
                http.post().uri("/internal/v1/reservas/{ref}/liberar", referencia).retrieve().toBodilessEntity();
                return;
            } catch (RestClientException e) {
                ultimo = e;
                log.warn("Intento {} de liberar la reserva {} fallo: {}", i, referencia, e.getMessage());
            }
        }
        throw noDisponible(ultimo);
    }

    private static ServicioNoDisponibleException noDisponible(Exception causa) {
        return new ServicioNoDisponibleException(
            "El catálogo no está disponible en este momento. Intenta nuevamente en unos minutos.", causa);
    }
    private static String mensaje(HttpClientErrorException e) {
        try {
            ErrorCatalogo error = e.getResponseBodyAs(ErrorCatalogo.class);
            if (error != null && error.mensaje() != null) return error.mensaje();
        } catch (RuntimeException ignorada) { /* respuesta sin el formato comun */ }
        return "El catálogo rechazó el pedido";
    }
    private record ErrorCatalogo(String mensaje) {}
}
