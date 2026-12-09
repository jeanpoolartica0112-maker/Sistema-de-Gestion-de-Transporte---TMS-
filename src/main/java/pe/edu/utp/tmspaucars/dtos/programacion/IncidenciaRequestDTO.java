package pe.edu.utp.tmspaucars.dtos.programacion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.CodePointLength;

public record IncidenciaRequestDTO(
        @NotBlank @CodePointLength(max = 255) String incidencia,
        @NotNull @Positive Integer idUsuario
) {
    public IncidenciaRequestDTO {
        if (incidencia != null) {
            incidencia = incidencia.strip();
        }
    }
}
