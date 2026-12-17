package gaselvolcan.pedidos.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI definicion() {
        return new OpenAPI()
            .addServersItem(new io.swagger.v3.oas.models.servers.Server().url("/"))
            .info(new Info()
                .title("Gas El Volcán - API Pedidos")
                .version("v1")
                .description("Boletas, detalles y estados. El stock lo administra Catálogo."))
            .addSecurityItem(
                new SecurityRequirement().addList("bearerAuth")
            )
            .components(
                new Components().addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                )
            );
    }
}