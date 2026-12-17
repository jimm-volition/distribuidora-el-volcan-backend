package gaselvolcan.catalogo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica a otros microservicios en /internal/** con una clave compartida.
 * El JWT de un usuario no sirve aqui: un cliente no puede descontar stock por su cuenta.
 */
@Component
public class ClaveInternaFilter extends OncePerRequestFilter {
    public static final String CABECERA = "X-Clave-Interna";
    private final byte[] clave;

    public ClaveInternaFilter(@Value("${app.clave-interna}") String clave) {
        if (clave == null || clave.length() < 16) {
            throw new IllegalStateException("Configura CLAVE_INTERNA (16 caracteres o más, igual que Pedidos)");
        }
        this.clave = clave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !req.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
        throws ServletException, IOException {
        String recibida = req.getHeader(CABECERA);
        // MessageDigest.isEqual compara en tiempo constante.
        if (recibida != null && MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8))) {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "servicio-interno", null, List.of(new SimpleGrantedAuthority("ROLE_SERVICIO"))));
        }
        chain.doFilter(req, res);
    }
}
