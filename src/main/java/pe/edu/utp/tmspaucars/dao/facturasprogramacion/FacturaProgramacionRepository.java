package pe.edu.utp.tmspaucars.dao.facturasprogramacion;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.tmspaucars.models.FacturasProgramacion;

import java.util.Collection;
import java.util.List;

public interface FacturaProgramacionRepository extends JpaRepository<FacturasProgramacion, FacturasProgramacion.Clave> {
    boolean existsByCodigoViaje(Integer codigoViaje);
    List<FacturasProgramacion> findByCodigoViajeIn(Collection<Integer> codigosViaje);
}
