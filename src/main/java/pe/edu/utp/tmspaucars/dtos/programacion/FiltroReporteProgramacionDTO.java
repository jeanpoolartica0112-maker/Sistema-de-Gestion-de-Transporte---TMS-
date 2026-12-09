package pe.edu.utp.tmspaucars.dtos.programacion;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record FiltroReporteProgramacionDTO(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        String placa,
        String tracto,
        String acoplado,
        String origen,
        String destino,
        String ruta,
        String estado,
        String razonSocial,
        String nombreConductor
) {
    public FiltroViajeDTO comoFiltroViaje(String estado) {
        return new FiltroViajeDTO(estado, placa, tracto, acoplado, origen, destino, razonSocial, nombreConductor,
                fechaInicio, fechaFin, null, null);
    }
}
