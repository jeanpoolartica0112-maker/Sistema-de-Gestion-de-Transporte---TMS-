package pe.edu.utp.tmspaucars.models;

import java.math.BigDecimal;

public record ResumenCobro(BigDecimal totalCobrado, BigDecimal saldoPendiente, String estadoCobro) {
    public static ResumenCobro calcular(BigDecimal montoTotal, BigDecimal totalCobrado) {
        BigDecimal saldo = montoTotal.subtract(totalCobrado);
        String estado = totalCobrado.signum() == 0 ? "PENDIENTE" : saldo.signum() > 0 ? "PARCIAL" : "COBRADO";
        return new ResumenCobro(totalCobrado, saldo, estado);
    }
}
