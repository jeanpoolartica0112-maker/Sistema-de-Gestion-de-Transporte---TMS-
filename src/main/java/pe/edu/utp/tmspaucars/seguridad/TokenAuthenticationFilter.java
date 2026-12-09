package pe.edu.utp.tmspaucars.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.edu.utp.tmspaucars.dao.UsuarioRepository;
import pe.edu.utp.tmspaucars.models.Usuario;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@RequiredArgsConstructor
class TokenAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";

    private final TokenService tokenService;
    private final UsuarioRepository usuarioRepository;
    private final PathPatternRequestMatcher login;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return login.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            Integer idUsuario = tokenService.buscarUsuario(authorization.substring(BEARER.length()));
            if (idUsuario != null) {
                usuarioRepository.findById(idUsuario)
                        .filter(usuario -> Integer.valueOf(1).equals(usuario.getEstado()))
                        .ifPresent(this::autenticar);
            }
        }

        chain.doFilter(request, response);
    }

    private void autenticar(Usuario usuario) {
        String rol = usuario.getRol().strip().toUpperCase(Locale.ROOT);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                usuario.getIdUsuario(), null, List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
