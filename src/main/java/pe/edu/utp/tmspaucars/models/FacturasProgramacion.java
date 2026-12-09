package pe.edu.utp.tmspaucars.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.math.BigDecimal;


@Entity
@Table(name = "facturas_programacion")
@IdClass(FacturasProgramacion.Clave.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FacturasProgramacion {
    @Id
    @Column(name = "id_factura")
    private Integer idFactura;

    @Id
    @Column(name = "codigo_viaje")
    private Integer codigoViaje;

    @Column(name = "importe")
    private BigDecimal importe;

    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Clave implements Serializable {
        private Integer idFactura;
        private Integer codigoViaje;
    }
}
