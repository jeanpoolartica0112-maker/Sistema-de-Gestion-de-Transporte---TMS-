package pe.edu.utp.tmspaucars.dtos;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record FiltroFacturasPendientesDTO(
        String tipo,
        String filtro,
        String razonSocial,
        Boolean soloVencidas,
        String estadoVencimiento,
        String estadoCobro,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin
) {}
