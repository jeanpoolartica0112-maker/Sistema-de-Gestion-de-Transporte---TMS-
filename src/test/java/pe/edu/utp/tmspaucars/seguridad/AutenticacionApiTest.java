package pe.edu.utp.tmspaucars.seguridad;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import pe.edu.utp.tmspaucars.controllers.AuthController;
import pe.edu.utp.tmspaucars.controllers.ReporteController;
import pe.edu.utp.tmspaucars.controllers.UsuarioController;
import pe.edu.utp.tmspaucars.dao.UsuarioRepository;
import pe.edu.utp.tmspaucars.models.Usuario;
import pe.edu.utp.tmspaucars.services.reportes.ReporteService;
import pe.edu.utp.tmspaucars.services.usuario.UsuarioService;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AutenticacionApiTest {
    private static final String REPORTE = "/api/reportes/facturas-pendientes";
    private static final String LOGIN = "/api/auth/login";

    @Test
    void validaElTokenYElEstadoDelUsuarioEnCadaPeticion() throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.register(Config.class);
            context.addBeanFactoryPostProcessor(factory -> {
                factory.registerSingleton("usuarioRepository", mock(UsuarioRepository.class));
                factory.registerSingleton("usuarioService", mock(UsuarioService.class));
                factory.registerSingleton("reporteService", mock(ReporteService.class));
            });
            context.refresh();

            var repositorio = context.getBean(UsuarioRepository.class);
            var encoder = context.getBean(PasswordEncoder.class);
            var usuario = Usuario.builder()
                    .idUsuario(7)
                    .username("usuario")
                    .nombreCompleto("Usuario de prueba")
                    .password(encoder.encode("clave"))
                    .rol("OPERADOR")
                    .estado(1)
                    .build();
            when(repositorio.findByUsername("usuario")).thenReturn(Optional.of(usuario));
            when(repositorio.findById(7)).thenReturn(Optional.of(usuario));

            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context)
                    .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                    .build();

            mvc.perform(get(REPORTE))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
            mvc.perform(get(REPORTE).header(HttpHeaders.AUTHORIZATION, "Bearer invalido"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"usuario\",\"password\":\"incorrecta\"}"))
                    .andExpect(status().isUnauthorized());

            String respuesta = mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"usuario\",\"password\":\"clave\"}"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.idUsuario").value(7))
                    .andExpect(jsonPath("$.expiresIn").value(28800))
                    .andReturn().getResponse().getContentAsString();
            String authorization = "Bearer " + JsonPath.<String>read(respuesta, "$.token");

            mvc.perform(get(REPORTE).header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().isOk());
            mvc.perform(get(REPORTE)).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/usuarios").header(HttpHeaders.AUTHORIZATION, authorization)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());

            usuario.setRol("Administrador");
            mvc.perform(post("/api/usuarios").header(HttpHeaders.AUTHORIZATION, authorization)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isCreated());

            usuario.setEstado(0);
            mvc.perform(get(REPORTE).header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().isUnauthorized());
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({ConfiguraciónSeguridad.class, TokenService.class, AuthController.class,
            ReporteController.class, UsuarioController.class})
    static class Config { }
}
