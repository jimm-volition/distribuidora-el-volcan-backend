package gaselvolcan.pedidos.client;

import gaselvolcan.pedidos.exception.*;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CatalogoClientTest {
    private static final String RESERVAS = "http://catalogo/internal/v1/reservas";
    private MockRestServiceServer catalogo;
    private CatalogoClient cliente;

    @BeforeEach void preparar() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://catalogo");
        catalogo = MockRestServiceServer.bindTo(builder).build();
        cliente = new CatalogoClient(builder.build());
    }
    @Test void leeLaReserva() {
        catalogo.expect(requestTo(RESERVAS)).andExpect(jsonPath("$.items[0].codigo").value("CL002"))
            .andRespond(withSuccess("""
                {"referencia":"r","items":[{"codigo":"CL002","nombre":"Cilindro","cantidad":2,
                 "precioResidencial":12000,"precioComercial":11000}]}""", MediaType.APPLICATION_JSON));
        assertEquals("Cilindro", cliente.reservar("r", Map.of("CL002", 2)).items().get(0).nombre());
    }
    @Test void conservaElMensajeDeStockInsuficiente() {
        catalogo.expect(requestTo(RESERVAS)).andRespond(withStatus(HttpStatus.CONFLICT)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"status\":409,\"mensaje\":\"Stock insuficiente para CL002\"}"));
        var e = assertThrows(ConflictoNegocioException.class, () -> cliente.reservar("r", Map.of("CL002", 2)));
        assertEquals("Stock insuficiente para CL002", e.getMessage());
    }
    @Test void errorDeCatalogoSeInformaComoNoDisponible() {
        catalogo.expect(requestTo(RESERVAS)).andRespond(withServerError());
        assertThrows(ServicioNoDisponibleException.class, () -> cliente.reservar("r", Map.of("CL002", 2)));
    }
    @Test void reintentaLiberar() {
        catalogo.expect(ExpectedCount.twice(), requestTo(RESERVAS + "/r/liberar")).andRespond(withServerError());
        catalogo.expect(requestTo(RESERVAS + "/r/liberar")).andRespond(withNoContent());
        cliente.liberar("r");
        catalogo.verify();
    }
}
