package pe.edu.utp.tmspaucars.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

public record CobroCreadoDTO(
        @JsonProperty("id_cobro") Integer idCobro,
        @JsonProperty("monto_recibido") BigDecimal montoRecibido,
        List<Abono> abonos,
        String message
) {
    public record Abono(
            @JsonProperty("id_finanzas") Integer idFinanzas,
            @JsonProperty("id_factura") Integer idFactura,
            @JsonProperty("monto_cobrado") BigDecimal montoCobrado,
            @JsonProperty("monto_detraccion") BigDecimal montoDetraccion,
            BigDecimal ajuste,
            @JsonProperty("total_neto") BigDecimal totalNeto,
            @JsonProperty("total_cobrado") BigDecimal totalCobrado,
            @JsonProperty("saldo_pendiente") BigDecimal saldoPendiente,
            @JsonProperty("estado_cobro") String estadoCobro
    ) {}
}
