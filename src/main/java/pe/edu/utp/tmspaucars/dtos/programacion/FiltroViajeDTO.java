package pe.edu.utp.tmspaucars.dtos.programacion;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.time.LocalDate;

public record FiltroViajeDTO(
        String estado,
        String placa,
        String tracto,
        String acoplado,
        String origen,
        String destino,
        @JsonAlias({"razonsocial", "razon_social"}) String razonSocial,
        @JsonAlias({"conductor", "nombre_conductor"}) String nombreConductor,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        Integer pagina,
        Integer tamanioPagina
) {}
