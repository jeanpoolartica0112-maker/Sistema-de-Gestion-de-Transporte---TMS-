package pe.edu.utp.tmspaucars.dao.reportes;

import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroReporteProgramacionDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ReporteDao {

    List<Map<String, Object>> despachosPorRuta(LocalDate desde, LocalDate hasta, String origen, String destino);
    List<Map<String, Object>> despachosPorRutaYUnidad(LocalDate desde, LocalDate hasta, String origen, String destino);

    List<Map<String, Object>> resumenViajesPorEstado(FiltroReporteProgramacionDTO filtro);
    List<Map<String, Object>> detalleViajes(FiltroReporteProgramacionDTO filtro);
    List<Map<String, Object>> incidenciasViajes(FiltroReporteProgramacionDTO filtro);

    List<Map<String, Object>> facturasPorCobrar(FiltroFacturasPendientesDTO filtro, String vencimiento, String estado);
    List<Map<String, Object>> facturasPorPagar(FiltroFacturasPendientesDTO filtro, String vencimiento, String estado);
    List<Map<String, Object>> facturasComportamientoPago(FiltroFacturasPendientesDTO filtro, String vencimiento, String estado);

    List<Map<String, Object>> ingresosPorMes(LocalDate desde, LocalDate hasta);
    Optional<List<Map<String, Object>>> egresosPorMes(LocalDate desde, LocalDate hasta);

    List<Map<String, Object>> productividadPorUnidad(LocalDate desde, LocalDate hasta);
    List<Map<String, Object>> productividadPorConductor(LocalDate desde, LocalDate hasta);
}
