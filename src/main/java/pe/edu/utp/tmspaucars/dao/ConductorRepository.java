package pe.edu.utp.tmspaucars.dao;

import pe.edu.utp.tmspaucars.models.Conductor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ConductorRepository extends JpaRepository<Conductor, String> {
    List<Conductor> findByIdConductorContainingOrNombresContainingIgnoreCaseOrApellidosContainingIgnoreCase(
            String dni, String nombres, String apellidos);
}
