package pe.edu.utp.tmspaucars.dao.reportes;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface ReporteDao {


    List<Map<String, Object>> despachosPorRuta(LocalDate desde, LocalDate hasta, String origen, String destino);
    List<Map<String, Object>> despachosPorRutaYUnidad(LocalDate desde, LocalDate hasta, String origen, String destino);

    List<Map<String, Object>> resumenViajesPorEstado(LocalDate desde, LocalDate hasta);
    List<Map<String, Object>> detalleViajes(String estado, LocalDate desde, LocalDate hasta);

    List<Map<String, Object>> facturasPorCobrar(String filtroCliente, boolean soloVencidas);
    List<Map<String, Object>> facturasPorPagar(String filtroProveedor, boolean soloVencidas);

    List<Map<String, Object>> ingresosPorMes(LocalDate desde, LocalDate hasta);
    List<Map<String, Object>> egresosPorMes(LocalDate desde, LocalDate hasta);

    List<Map<String, Object>> productividadPorUnidad(LocalDate desde, LocalDate hasta);
    List<Map<String, Object>> productividadPorConductor(LocalDate desde, LocalDate hasta);
}
