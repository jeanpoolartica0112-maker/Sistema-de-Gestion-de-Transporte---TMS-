package pe.edu.utp.tmspaucars.dtos;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record FiltroReporteCobrosDTO(
        Integer idCobro,
        String ruc,
        String razonSocial,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin
) {}
