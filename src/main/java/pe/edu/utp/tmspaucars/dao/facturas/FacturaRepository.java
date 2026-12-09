package pe.edu.utp.tmspaucars.dao.facturas;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.models.Factura;

import java.util.Optional;

@Repository
public interface FacturaRepository extends JpaRepository<Factura, Integer> {
    boolean existsByNumeroFactura(String numeroFactura);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Factura> findByIdFactura(Integer idFactura);
}
