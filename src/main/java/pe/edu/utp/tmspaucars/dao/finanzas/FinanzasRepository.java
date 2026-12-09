package pe.edu.utp.tmspaucars.dao.finanzas;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.models.Finanzas;

import java.math.BigDecimal;

@Repository
public interface FinanzasRepository extends JpaRepository<Finanzas, Integer> {
    @Query("""
            SELECT COALESCE(SUM(abono.montoCobrado), 0) FROM Finanzas abono
            WHERE abono.idFactura = :idFactura AND abono.estadoCobro IN ('PARCIAL', 'COBRADO')
            """)
    BigDecimal totalCobrado(@Param("idFactura") Integer idFactura);
}
