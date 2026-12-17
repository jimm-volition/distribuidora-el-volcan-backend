package gaselvolcan.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

/** Levanta el gateway contra un Catalogo falso; Pedidos queda apuntando a un puerto cerrado. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTest {
    private static final String REACT = "http://localhost:5173";
    static HttpServer catalogo;
    @Value("${local.server.port}") int puerto;

    @DynamicPropertySource
    static void servicios(DynamicPropertyRegistry r) throws Exception {
        catalogo = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        catalogo.createContext("/", x -> {
            byte[] cuerpo = ("ruta=" + x.getRequestURI() + " origin=" + x.getRequestHeaders().getFirst("Origin")
                + " auth=" + x.getRequestHeaders().getFirst("Authorization")).getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(200, cuerpo.length);
            x.getResponseBody().write(cuerpo);
            x.close();
        });
        catalogo.start();
        r.add("CATALOGO_URL", () -> "http://localhost:" + catalogo.getAddress().getPort());
        r.add("PEDIDOS_URL", () -> "http://localhost:1");
        r.add("FRONTEND_URL", () -> REACT);
    }
    @AfterAll static void cerrar() { catalogo.stop(0); }

    private HttpResponse<String> get(String ruta, String origen) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
            .header("Origin", origen).header("Authorization", "Bearer abc").build(), HttpResponse.BodyHandlers.ofString());
    }
    @Test void enrutaConservaElTokenYAplicaCorsUnaVez() throws Exception {
        var r = get("/api/v1/productos?categoria=Mangueras", REACT);
        assertEquals(200, r.statusCode());
        assertEquals("ruta=/api/v1/productos?categoria=Mangueras origin=null auth=Bearer abc", r.body());
        assertEquals(1, r.headers().allValues("Access-Control-Allow-Origin").size());
    }
    @Test void rechazaOtroOrigen() throws Exception {
        assertEquals(403, get("/api/v1/productos", "http://otro.cl").statusCode());
    }
    @Test void noPublicaLosEndpointsInternos() throws Exception {
        assertEquals(404, get("/internal/v1/reservas/x/liberar", REACT).statusCode());
    }
    @Test void servicioCaidoResponde503() throws Exception {
        var r = get("/api/v1/boletas", REACT);
        assertEquals(503, r.statusCode());
        assertTrue(r.body().contains("mensaje"));
    }
    @Test void reuneLaDocumentacion() throws Exception {
        assertTrue(get("/docs/catalogo", REACT).body().startsWith("ruta=/v3/api-docs "));
    }
}
