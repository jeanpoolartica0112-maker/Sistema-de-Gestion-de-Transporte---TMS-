package pe.edu.utp.tmspaucars.services.reportes;

import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroReporteCobrosDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroReporteProgramacionDTO;

import java.time.LocalDate;
import java.util.Map;

public interface ReporteService {
    Map<String, Object> unidadesDespachadas(LocalDate desde, LocalDate hasta, String origen, String destino);
    Map<String, Object> viajesPorEstado(FiltroReporteProgramacionDTO filtro);
    Map<String, Object> facturasPendientes(FiltroFacturasPendientesDTO filtro);
    Map<String, Object> comportamientoPago(FiltroFacturasPendientesDTO filtro);
    Map<String, Object> cobros(FiltroReporteCobrosDTO filtro);
    Map<String, Object> resumenFinanciero(LocalDate desde, LocalDate hasta);
    Map<String, Object> productividad(LocalDate desde, LocalDate hasta);
}
