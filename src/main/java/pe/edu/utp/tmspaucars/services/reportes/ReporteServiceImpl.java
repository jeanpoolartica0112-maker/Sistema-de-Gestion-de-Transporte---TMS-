package pe.edu.utp.tmspaucars.services.reportes;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.utp.tmspaucars.dao.reportes.ReporteDao;
import pe.edu.utp.tmspaucars.models.EstadoProgramacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class ReporteServiceImpl implements ReporteService {

    private final ReporteDao reporteDao;

    private static void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser mayor a la fecha fin");
        }
    }

    private static BigDecimal dec(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal b) return b;
        return new BigDecimal(o.toString());
    }

    private static Map<String, Object> rango(LocalDate desde, LocalDate hasta) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fechaInicio", desde);
        m.put("fechaFin", hasta);
        return m;
    }

    @Override
    public Map<String, Object> unidadesDespachadas(LocalDate desde, LocalDate hasta, String origen, String destino) {
        validarRango(desde, hasta);
        List<Map<String, Object>> porRuta = reporteDao.despachosPorRuta(desde, hasta, origen, destino);

        long totalViajes = porRuta.stream().mapToLong(r -> ((Number) r.get("totalViajes")).longValue()).sum();
        BigDecimal totalFlete = porRuta.stream().map(r -> dec(r.get("montoFlete"))).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> resp = new LinkedHashMap<>(rango(desde, hasta));
        resp.put("totalViajes", totalViajes);
        resp.put("totalMontoFlete", totalFlete);
        resp.put("porRuta", porRuta);
        resp.put("porRutaYUnidad", reporteDao.despachosPorRutaYUnidad(desde, hasta, origen, destino));
        return resp;
    }

    @Override
    public Map<String, Object> viajesPorEstado(String estado, LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);

        String estadoNormalizado = null;
        if (estado != null && !estado.isBlank()) {
            try {
                estadoNormalizado = EstadoProgramacion.valueOf(estado.trim().toUpperCase().replace(' ', '_')).name();
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Estado inválido. Valores permitidos: PROGRAMADO, EN_RUTA, ENTREGADO, CANCELADO");
            }
        }

        // Resumen con los 4 estados siempre presentes (aunque tengan 0 viajes)
        Map<String, Map<String, Object>> resumen = new LinkedHashMap<>();
        for (EstadoProgramacion e : EstadoProgramacion.values()) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("estado", e.name());
            fila.put("cantidad", 0L);
            fila.put("montoFlete", BigDecimal.ZERO);
            resumen.put(e.name(), fila);
        }
        for (Map<String, Object> r : reporteDao.resumenViajesPorEstado(desde, hasta)) {
            Map<String, Object> fila = resumen.get(String.valueOf(r.get("estado")));
            if (fila != null) {
                fila.put("cantidad", ((Number) r.get("cantidad")).longValue());
                fila.put("montoFlete", dec(r.get("montoFlete")));
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>(rango(desde, hasta));
        resp.put("resumen", new ArrayList<>(resumen.values()));
        resp.put("viajes", reporteDao.detalleViajes(estadoNormalizado, desde, hasta));
        return resp;
    }

    @Override
    public Map<String, Object> facturasPendientes(String tipo, String filtro, boolean soloVencidas) {
        String t = tipo == null ? "COBRAR" : tipo.trim().toUpperCase();
        List<Map<String, Object>> datos;
        switch (t) {
            case "COBRAR" -> datos = reporteDao.facturasPorCobrar(filtro, soloVencidas);
            case "PAGAR" -> datos = reporteDao.facturasPorPagar(filtro, soloVencidas);
            default -> throw new IllegalArgumentException("Tipo inválido. Use COBRAR o PAGAR");
        }

        BigDecimal totalSaldo = BigDecimal.ZERO;
        BigDecimal totalVencido = BigDecimal.ZERO;
        for (Map<String, Object> d : datos) {
            BigDecimal saldo = dec(d.get("saldo"));
            totalSaldo = totalSaldo.add(saldo);
            if (d.get("diasVencido") != null && ((Number) d.get("diasVencido")).longValue() > 0) {
                totalVencido = totalVencido.add(saldo);
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("tipo", t);
        resp.put("totalDocumentos", datos.size());
        resp.put("totalSaldo", totalSaldo);
        resp.put("totalVencido", totalVencido);
        resp.put("datos", datos);
        return resp;
    }

    @Override
    public Map<String, Object> resumenFinanciero(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Debe indicar fechaInicio y fechaFin");
        }
        validarRango(desde, hasta);

        Map<String, BigDecimal[]> porPeriodo = new TreeMap<>(); // [0]=ingresos, [1]=egresos
        for (Map<String, Object> r : reporteDao.ingresosPorMes(desde, hasta)) {
            porPeriodo.computeIfAbsent(String.valueOf(r.get("periodo")), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO})[0] = dec(r.get("total"));
        }
        for (Map<String, Object> r : reporteDao.egresosPorMes(desde, hasta)) {
            porPeriodo.computeIfAbsent(String.valueOf(r.get("periodo")), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO})[1] = dec(r.get("total"));
        }

        BigDecimal totalIngresos = BigDecimal.ZERO;
        BigDecimal totalEgresos = BigDecimal.ZERO;
        List<Map<String, Object>> detalle = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> e : porPeriodo.entrySet()) {
            BigDecimal ing = e.getValue()[0];
            BigDecimal egr = e.getValue()[1];
            totalIngresos = totalIngresos.add(ing);
            totalEgresos = totalEgresos.add(egr);
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("periodo", e.getKey());
            fila.put("ingresos", ing);
            fila.put("egresos", egr);
            fila.put("balance", ing.subtract(egr));
            detalle.add(fila);
        }

        Map<String, Object> resp = new LinkedHashMap<>(rango(desde, hasta));
        resp.put("totalIngresos", totalIngresos);
        resp.put("totalEgresos", totalEgresos);
        resp.put("balance", totalIngresos.subtract(totalEgresos));
        resp.put("detallePorMes", detalle);
        return resp;
    }

    @Override
    public Map<String, Object> productividad(LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);
        Map<String, Object> resp = new LinkedHashMap<>(rango(desde, hasta));
        resp.put("porUnidad", reporteDao.productividadPorUnidad(desde, hasta));
        resp.put("porConductor", reporteDao.productividadPorConductor(desde, hasta));
        return resp;
    }
}
