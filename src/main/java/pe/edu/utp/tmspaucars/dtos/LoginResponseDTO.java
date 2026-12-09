package pe.edu.utp.tmspaucars.dtos;

public record LoginResponseDTO(
        Integer idUsuario,
        String username,
        String nombreCompleto,
        String rol,
        String token,
        long expiresIn
) { }
