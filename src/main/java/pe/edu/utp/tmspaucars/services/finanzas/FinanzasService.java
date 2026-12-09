package pe.edu.utp.tmspaucars.services.finanzas;

import org.springframework.data.domain.Page;
import pe.edu.utp.tmspaucars.dtos.CobroCreadoDTO;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;

import java.util.List;
import java.util.Map;

public interface FinanzasService {
    List<Map<String, Object>> listarFinanzasListaGeneral();
    Page<Map<String, Object>> listarFinanzasPorFactura(FiltroFacturasPendientesDTO filtro, Integer pagina,
                                                       Integer tamanioPagina);
    List<Map<String, Object>> listarFacturasPendientes(String ruc);
    List<Map<String, Object>> listarBancosActivos();
    List<Map<String, Object>> listarCobros();
    Map<String, Object> obtenerCobro(Integer idCobro);
    CobroCreadoDTO registrarCobro(CobroRequestDTO datos);
}
