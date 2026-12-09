package pe.edu.utp.tmspaucars.dao.facturas;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FacturaReporteDao {
    List<Map<String, Object>> listarFacturasListaGeneral();
    List<Map<String, Object>> listarFacturas();
    Optional<Map<String, Object>> obtenerFactura(Integer idFactura);
    List<Map<String, Object>> obtenerViajesFactura(Integer idFactura);
    List<Map<String, Object>> listarViajesPendientes(String ruc);
}
