package pe.edu.utp.tmspaucars.dao;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.models.Unidad;

import java.util.Optional;

@Repository
public interface UnidadRepository extends JpaRepository<Unidad, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Unidad> findParaEliminarByPlaca(String placa);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<Unidad> findParaAsignarByPlaca(String placa);
}
