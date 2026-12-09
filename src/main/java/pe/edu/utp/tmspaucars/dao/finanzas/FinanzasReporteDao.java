package pe.edu.utp.tmspaucars.dao.finanzas;

import java.util.List;
import java.util.Map;

public interface FinanzasReporteDao {
    List<Map<String, Object>> listarFinanzasListaGeneral();
    List<Map<String, Object>> listarFinanzasPorFactura();
    List<Map<String, Object>> listarFacturasPendientes(String ruc);
    List<Map<String, Object>> listarAbonos(Integer idFactura);
}
