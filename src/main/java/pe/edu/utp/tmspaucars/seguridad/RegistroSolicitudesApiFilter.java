package pe.edu.utp.tmspaucars.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;

@Slf4j
class RegistroSolicitudesApiFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);

        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        Object ruta = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (autenticacion != null && autenticacion.getPrincipal() instanceof Integer idUsuario
                && ruta != null && ruta.toString().startsWith("/api/")) {
            log.info("evento=SOLICITUD_API metodo={} ruta={} estado={} idUsuario={} conParametros={}",
                    request.getMethod(), ruta, response.getStatus(), idUsuario, request.getQueryString() != null);
        }
    }
}
