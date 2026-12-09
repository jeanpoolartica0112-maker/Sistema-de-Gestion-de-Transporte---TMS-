package pe.edu.utp.tmspaucars.dtos;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.Locale;

public record FiltroFacturasPendientesDTO(
        String tipo,
        String filtro,
        String razonSocial,
        Boolean soloVencidas,
        String estadoVencimiento,
        String estadoCobro,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        TipoFecha tipoFecha
) {
    public FiltroFacturasPendientesDTO {
        tipoFecha = tipoFecha == null ? TipoFecha.VENCIMIENTO : tipoFecha;
    }

    public enum TipoFecha { EMISION, VENCIMIENTO }

    public String tipoNormalizado() {
        return tipo == null || tipo.isBlank() ? "COBRAR" : tipo.strip().toUpperCase(Locale.ROOT);
    }

    public String vencimientoNormalizado() {
        if (estadoVencimiento == null || estadoVencimiento.isBlank()) {
            return Boolean.TRUE.equals(soloVencidas) ? "VENCIDA" : null;
        }
        return switch (estadoVencimiento.strip().toUpperCase(Locale.ROOT)) {
            case "VIGENTE" -> "VIGENTE";
            case "VENCIDA", "VENCIDO" -> "VENCIDA";
            default -> throw new IllegalArgumentException("Estado de vencimiento inválido. Use VIGENTE o VENCIDA.");
        };
    }

    public String estadoCobroNormalizado() {
        if (estadoCobro == null || estadoCobro.isBlank()) {
            return null;
        }
        return switch (estadoCobro.strip().toUpperCase(Locale.ROOT)) {
            case "PENDIENTE" -> "PENDIENTE";
            case "PARCIAL" -> "PARCIAL";
            case "COBRADO", "COBRADA", "PAGADO", "PAGADA" -> "PAGAR".equals(tipoNormalizado()) ? "PAGADO" : "COBRADO";
            default -> throw new IllegalArgumentException("Estado de cobro inválido. Use PENDIENTE, PARCIAL o COBRADO.");
        };
    }
}
