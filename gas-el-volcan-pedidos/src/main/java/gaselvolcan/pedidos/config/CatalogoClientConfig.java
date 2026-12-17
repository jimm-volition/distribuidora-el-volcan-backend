package gaselvolcan.pedidos.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class CatalogoClientConfig {
    /** Con tiempos limite: si Catalogo se cuelga, Pedidos no se queda esperando para siempre. */
    @Bean
    RestClient catalogoRestClient(@Value("${app.catalogo.url}") String url,
                                  @Value("${app.clave-interna}") String clave) {
        if (clave == null || clave.length() < 16) {
            throw new IllegalStateException("Configura CLAVE_INTERNA (16 caracteres o más, igual que Catálogo)");
        }
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(fabrica)
            .defaultHeader("X-Clave-Interna", clave).build();
    }
}
