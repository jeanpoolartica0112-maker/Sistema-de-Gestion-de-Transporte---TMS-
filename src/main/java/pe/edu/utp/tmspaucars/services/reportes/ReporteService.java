package pe.edu.utp.tmspaucars.services.reportes;

import java.time.LocalDate;
import java.util.Map;

public interface ReporteService {
    Map<String, Object> unidadesDespachadas(LocalDate desde, LocalDate hasta, String origen, String destino);
    Map<String, Object> viajesPorEstado(String estado, LocalDate desde, LocalDate hasta);
    Map<String, Object> facturasPendientes(String tipo, String filtro, boolean soloVencidas);
    Map<String, Object> resumenFinanciero(LocalDate desde, LocalDate hasta);
    Map<String, Object> productividad(LocalDate desde, LocalDate hasta);
}
