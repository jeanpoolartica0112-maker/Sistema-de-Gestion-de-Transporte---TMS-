package pe.edu.utp.tmspaucars.seguridad;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Service
public class TokenService {
    public static final Duration VIGENCIA = Duration.ofHours(8);

    private final SecureRandom aleatorio = new SecureRandom();
    private final Cache<String, Integer> sesiones = CacheBuilder.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(VIGENCIA)
            .build();

    public String emitir(Integer idUsuario) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesiones.put(token, idUsuario);
        return token;
    }

    public Integer buscarUsuario(String token) {
        return sesiones.getIfPresent(token);
    }
}
