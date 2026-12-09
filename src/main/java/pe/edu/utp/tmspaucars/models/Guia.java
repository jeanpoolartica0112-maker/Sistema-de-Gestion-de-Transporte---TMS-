package pe.edu.utp.tmspaucars.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "guias", uniqueConstraints = @UniqueConstraint(
        name = Guia.RESTRICCION_IDENTIDAD,
        columnNames = {"tipo_guia", "serie", "correlativa"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Guia {

    public static final String RESTRICCION_IDENTIDAD = "uk_guias_tipo_serie_correlativa";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_guia")
    private Integer idGuia;

    @Column(name = "codigo_viaje", nullable = false)
    private Integer codigoViaje;

    @Column(name = "tipo_guia", nullable = false, length = 2)
    private String tipoGuia; // '09' o '31'

    @Column(name = "serie", length = 10)
    private String serie;

    @Column(name = "correlativa", length = 15)
    private String correlativa;

    @Column(name = "ruta_imagen", length = 255)
    private String rutaImagen;

    @Column(name = "recibida", length = 2)
    private String recibida; // 'SI' o 'NO'

    @Column(name = "fecha_recibida")
    private LocalDateTime fechaRecibida;

    @Column(name = "usuario", nullable = false)
    private Integer usuario;
}
