package pe.edu.utp.tmspaucars.dao.programacion;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.models.ProgramacionUnidad;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProgramacionRepository extends JpaRepository<ProgramacionUnidad, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProgramacionUnidad> findByCodigoViaje(Integer codigoViaje);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT viaje FROM ProgramacionUnidad viaje
            WHERE viaje.codigoViaje IN :codigos
            ORDER BY viaje.codigoViaje
            """)
    List<ProgramacionUnidad> bloquearViajesParaFacturar(@Param("codigos") List<Integer> codigos);

    List<ProgramacionUnidad> findByTracto(String tracto);
    List<ProgramacionUnidad> findByIdConductor(String idConductor);

    boolean existsByIdConductor(String idConductor);
    boolean existsByRuc(String ruc);
    boolean existsByTractoOrAcoplado(String tracto, String acoplado);
}
