package pe.edu.utp.tmspaucars.seguridad;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import pe.edu.utp.tmspaucars.dao.UsuarioRepository;

import java.nio.charset.StandardCharsets;

@Configuration
public class ConfiguraciónSeguridad {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, TokenService tokenService,
                                           UsuarioRepository usuarioRepository) throws Exception {
        var login = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login");
        http
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write("{\"detail\":\"Sesión no válida o vencida.\"}");
                }))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(login).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/usuarios", "/api/usuarios/**")
                                .hasAnyRole("ADMIN", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/usuarios", "/api/usuarios/**")
                                .hasAnyRole("ADMIN", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/usuarios", "/api/usuarios/**")
                                .hasAnyRole("ADMIN", "ADMINISTRADOR")
                        .anyRequest().authenticated())
                .addFilterBefore(new TokenAuthenticationFilter(tokenService, usuarioRepository, login),
                        AnonymousAuthenticationFilter.class);
        return http.build();
    }
}
