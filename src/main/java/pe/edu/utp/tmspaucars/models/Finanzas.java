package pe.edu.utp.tmspaucars.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "finanzas")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Finanzas {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_finanzas")
    private Integer idFinanzas;

    @Column(name = "id_factura")
    private Integer idFactura;

    @Column(name = "fecha_abono", nullable = false)
    private LocalDate fechaAbono;

    @Column(name = "monto_cobrado")
    private BigDecimal montoCobrado;

    @Column(name = "estado_cobro")
    private String estadoCobro;

    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "id_cobro")
    private Integer idCobro;

    @Column(name = "monto_detraccion", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoDetraccion;

    @Column(name = "ajuste", nullable = false, precision = 10, scale = 2)
    private BigDecimal ajuste;

    @Column(name = "concepto_ajuste", length = 255)
    private String conceptoAjuste;
}
