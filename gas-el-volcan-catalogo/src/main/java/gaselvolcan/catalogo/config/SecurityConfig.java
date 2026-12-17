package gaselvolcan.catalogo.config;

import gaselvolcan.catalogo.exception.ApiError;
import gaselvolcan.catalogo.security.ClaveInternaFilter;
import gaselvolcan.catalogo.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

/** CORS no se configura aqui: el navegador solo habla con el gateway. */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    JwtAuthenticationFilter jwtFilter,
                                    ClaveInternaFilter claveInternaFilter,
                                    JsonMapper json) throws Exception {
        return http.csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> responder(res, json, 401,
                    "Debes iniciar sesión", req.getRequestURI()))
                .accessDeniedHandler((req, res, ex) -> responder(res, json, 403,
                    "No tienes permisos para esta operación", req.getRequestURI())))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/productos", "/api/v1/productos/**",
                    "/api/v1/categorias", "/api/v1/categorias/**").permitAll()
                .requestMatchers("/internal/**").hasRole("SERVICIO") // solo otros microservicios
                .anyRequest().authenticated())
            .addFilterBefore(claveInternaFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    private void responder(HttpServletResponse res, JsonMapper json, int status,
                           String mensaje, String ruta) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getWriter(), new ApiError(LocalDateTime.now(), status,
            status == 401 ? "Unauthorized" : "Forbidden", mensaje, ruta, Map.of()));
    }
}
