package pe.edu.utp.tmspaucars.services.monitoreo;

import pe.edu.utp.tmspaucars.dtos.ProgramacionResponseDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroViajeDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.IncidenciaRequestDTO;
import pe.edu.utp.tmspaucars.models.EstadoProgramacion;

import java.util.Map;

public interface MonitoreoService {
    Map<String, Object> listarMonitoreoPaginados(FiltroViajeDTO filtro);
    void agregarIncidencia(Integer codigoViaje, IncidenciaRequestDTO dto);
    ProgramacionResponseDTO cambiarEstado(Integer codigoViaje, EstadoProgramacion nuevoEstado);
}
