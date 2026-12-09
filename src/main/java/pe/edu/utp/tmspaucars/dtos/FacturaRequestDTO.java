package pe.edu.utp.tmspaucars.dtos;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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

public record FacturaRequestDTO(
        @JsonProperty("fecha_emision") @JsonAlias("fechaEmision") @NotNull LocalDate fechaEmision,
        @JsonProperty("fecha_vcto") @JsonAlias("fechaVcto") @NotNull LocalDate fechaVcto,
        @JsonProperty("numero_factura") @JsonAlias("numeroFactura") @NotBlank @Size(max = 15) String numeroFactura,
        @NotBlank @Pattern(regexp = "[0-9]{11}") String ruc,
        @JsonProperty("monto_total") @JsonAlias("montoTotal")
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal montoTotal,
        @DecimalMin(value = "4", message = "debe ser 4")
        @DecimalMax(value = "4", message = "debe ser 4")
        BigDecimal detraccion,
        @JsonProperty("id_usuario") @JsonAlias("idUsuario") @NotNull @Positive Integer idUsuario,
        @NotEmpty List<@NotNull @Valid Viaje> viajes
) {
    public FacturaRequestDTO {
        numeroFactura = numeroFactura == null ? null : numeroFactura.strip();
        detraccion = detraccion == null ? BigDecimal.valueOf(4) : detraccion;
    }

    public record Viaje(
            @JsonProperty("codigo_viaje") @JsonAlias("codigoViaje") @NotNull @Positive Integer codigoViaje,
            @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal importe
    ) {}
}
