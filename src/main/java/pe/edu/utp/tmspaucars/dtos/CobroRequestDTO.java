package pe.edu.utp.tmspaucars.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

public record CobroRequestDTO(
        @NotBlank @Pattern(regexp = "[0-9]{11}") String ruc,
        @JsonProperty("fecha_operacion") @NotNull LocalDate fechaOperacion,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String moneda,
        @JsonProperty("medio_pago") @NotBlank @Pattern(regexp = "BANCO|EFECTIVO") String medioPago,
        @JsonProperty("id_banco") @Positive Integer idBanco,
        @JsonProperty("numero_operacion") @Size(max = 64) String numeroOperacion,
        @JsonProperty("monto_recibido") @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal montoRecibido,
        @JsonProperty("referencia_voucher") @Size(max = 512) String referenciaVoucher,
        @JsonProperty("id_usuario") @NotNull @Positive Integer idUsuario,
        @NotEmpty List<@NotNull @Valid Aplicacion> facturas
) {
    public CobroRequestDTO {
        moneda = moneda == null ? null : moneda.strip().toUpperCase(Locale.ROOT);
        if ("SOL".equals(moneda)) {
            moneda = "PEN";
        }
        medioPago = medioPago == null ? null : medioPago.strip().toUpperCase(Locale.ROOT);
    }

    public record Aplicacion(
            @JsonProperty("id_factura") @NotNull @Positive Integer idFactura,
            @JsonProperty("monto_cobrado") @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal montoCobrado,
            @JsonProperty("monto_detraccion") @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal montoDetraccion,
            @Digits(integer = 8, fraction = 2) BigDecimal ajuste,
            @JsonProperty("concepto_ajuste") @Size(max = 255) String conceptoAjuste
    ) {
        public Aplicacion {
            montoDetraccion = montoDetraccion == null ? BigDecimal.ZERO : montoDetraccion;
            ajuste = ajuste == null ? BigDecimal.ZERO : ajuste;
        }
    }
}
