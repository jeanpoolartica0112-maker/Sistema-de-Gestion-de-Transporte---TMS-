package pe.edu.utp.tmspaucars.dtos;

import pe.edu.utp.tmspaucars.models.EstadoVigencia;
import pe.edu.utp.tmspaucars.models.Unidad;

import java.time.LocalDate;

public record UnidadResponseDTO(
        String placa, String tipo, Integer capacidadCarga,
        String configuracionVehicular, String certificadoVehicular,
        LocalDate fechaSoat, LocalDate fechaRevisionTecnica,
        EstadoVigencia estadoSoat, EstadoVigencia estadoRevisionTecnica
) {
    public static UnidadResponseDTO from(Unidad unidad) {
        return from(unidad, LocalDate.now());
    }

    public static UnidadResponseDTO from(Unidad unidad, LocalDate hoy) {
        LocalDate fechaSoat = unidad.getFechaSoat();
        LocalDate fechaRevisionTecnica = unidad.getFechaRevisionTecnica();
        return new UnidadResponseDTO(
                unidad.getPlaca(), unidad.getTipo(), unidad.getCapacidadCarga(),
                unidad.getConfiguracionVehicular(), unidad.getCertificadoVehicular(),
                fechaSoat, fechaRevisionTecnica,
                EstadoVigencia.desdeFechaVencimiento(fechaSoat, hoy),
                EstadoVigencia.desdeFechaVencimiento(fechaRevisionTecnica, hoy)
        );
    }
}
