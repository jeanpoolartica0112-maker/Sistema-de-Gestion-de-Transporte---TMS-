package pe.edu.utp.tmspaucars.models;

import java.time.LocalDate;

public enum EstadoVigencia {
    VIGENTE,
    POR_VENCER,
    VENCIDO,
    SIN_FECHA;

    private static final int DIAS_AVISO_VENCIMIENTO = 15;

    public static EstadoVigencia desdeFechaVencimiento(LocalDate vencimiento, LocalDate hoy) {
        if (vencimiento == null) {
            return SIN_FECHA;
        }
        if (vencimiento.isBefore(hoy)) {
            return VENCIDO;
        }
        return vencimiento.isAfter(hoy.plusDays(DIAS_AVISO_VENCIMIENTO)) ? VIGENTE : POR_VENCER;
    }
}
