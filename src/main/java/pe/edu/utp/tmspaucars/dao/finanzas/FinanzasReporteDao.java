package pe.edu.utp.tmspaucars.dao.finanzas;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;

import java.util.List;
import java.util.Map;

public interface FinanzasReporteDao {
    List<Map<String, Object>> listarFinanzasListaGeneral();
    Page<Map<String, Object>> listarFinanzasPorFactura(FiltroFacturasPendientesDTO filtro, String vencimiento,
                                                       String estado, Pageable pageable);
    List<Map<String, Object>> listarFacturasPendientes(String ruc);
    List<Map<String, Object>> listarAbonos(Integer idFactura);
}
