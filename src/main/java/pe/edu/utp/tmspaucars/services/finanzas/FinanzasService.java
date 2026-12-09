package pe.edu.utp.tmspaucars.services.finanzas;

import pe.edu.utp.tmspaucars.dtos.CobroCreadoDTO;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;

import java.util.List;
import java.util.Map;

public interface FinanzasService {
    List<Map<String, Object>> listarFinanzasListaGeneral();
    List<Map<String, Object>> listarFinanzasPorFactura();
    List<Map<String, Object>> listarFacturasPendientes(String ruc);
    List<Map<String, Object>> listarBancosActivos();
    CobroCreadoDTO registrarCobro(CobroRequestDTO datos);
}
