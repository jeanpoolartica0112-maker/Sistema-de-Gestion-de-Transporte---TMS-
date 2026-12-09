package pe.edu.utp.tmspaucars.services.reportes;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.tmspaucars.dao.finanzas.CobroDao;
import pe.edu.utp.tmspaucars.dao.reportes.ReporteDao;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroReporteCobrosDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroReporteProgramacionDTO;
import pe.edu.utp.tmspaucars.models.EstadoProgramacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class ReporteServiceImpl implements ReporteService {

    private final ReporteDao reporteDao;
    private final CobroDao cobroDao;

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
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> viajesPorEstado(FiltroReporteProgramacionDTO filtro) {
        Map<String, Map<String, Object>> resumen = new LinkedHashMap<>();
        for (EstadoProgramacion e : EstadoProgramacion.values()) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("estado", e.name());
            fila.put("cantidad", 0L);
            fila.put("montoFlete", BigDecimal.ZERO);
            resumen.put(e.name(), fila);
        }
        for (Map<String, Object> r : reporteDao.resumenViajesPorEstado(filtro)) {
            Map<String, Object> fila = resumen.get(String.valueOf(r.get("estado")));
            if (fila != null) {
                fila.put("cantidad", ((Number) r.get("cantidad")).longValue());
                fila.put("montoFlete", dec(r.get("montoFlete")));
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>(rango(filtro.fechaInicio(), filtro.fechaFin()));
        resp.put("resumen", new ArrayList<>(resumen.values()));
        resp.put("viajes", reporteDao.detalleViajes(filtro));
        resp.put("incidencias", reporteDao.incidenciasViajes(filtro));
        return resp;
    }

    @Override
    public Map<String, Object> facturasPendientes(FiltroFacturasPendientesDTO filtro) {
        validarRango(filtro.fechaInicio(), filtro.fechaFin());
        String tipo = filtro.tipoNormalizado();
        String vencimiento = filtro.vencimientoNormalizado();
        String estadoCobro = filtro.estadoCobroNormalizado();
        List<Map<String, Object>> datos = switch (tipo) {
            case "COBRAR" -> reporteDao.facturasPorCobrar(filtro, vencimiento, estadoCobro);
            case "PAGAR" -> reporteDao.facturasPorPagar(filtro, vencimiento, estadoCobro);
            default -> throw new IllegalArgumentException("Tipo inválido. Use COBRAR o PAGAR");
        };

        BigDecimal totalSaldo = BigDecimal.ZERO;
        BigDecimal totalVencido = BigDecimal.ZERO;
        for (Map<String, Object> d : datos) {
            BigDecimal saldo = dec(d.get("saldo")).max(BigDecimal.ZERO);
            totalSaldo = totalSaldo.add(saldo);
            if ("VENCIDA".equals(d.get("situacion"))) {
                totalVencido = totalVencido.add(saldo);
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("tipo", tipo);
        resp.put("totalDocumentos", datos.size());
        resp.put("totalSaldo", totalSaldo);
        resp.put("totalVencido", totalVencido);
        resp.put("datos", datos);
        return resp;
    }

    @Override
    public Map<String, Object> comportamientoPago(FiltroFacturasPendientesDTO filtro) {
        validarRango(filtro.fechaInicio(), filtro.fechaFin());
        if (!"COBRAR".equals(filtro.tipoNormalizado())) {
            throw new IllegalArgumentException("El comportamiento de pago de clientes admite tipo COBRAR.");
        }
        String vencimiento = filtro.vencimientoNormalizado();
        String estado = filtro.estadoCobroNormalizado();
        List<Map<String, Object>> facturas = new ArrayList<>();
        Map<String, List<Map<String, Object>>> porCliente = new LinkedHashMap<>();
        for (Map<String, Object> documento : reporteDao.facturasComportamientoPago(filtro, vencimiento, estado)) {
            Map<String, Object> factura = new LinkedHashMap<>(documento);
            factura.put("puntualidad", evaluarPuntualidad(factura));
            facturas.add(factura);
            porCliente.computeIfAbsent((String) factura.get("ruc"), ruc -> new ArrayList<>()).add(factura);
        }

        Map<String, Object> resp = rango(filtro.fechaInicio(), filtro.fechaFin());
        resp.put("tipo", "COBRAR");
        resp.put("tipoFecha", filtro.tipoFecha());
        resp.put("totalClientes", porCliente.size());
        resp.put("totalDocumentos", facturas.size());
        resp.put("datos", porCliente.values().stream().map(ReporteServiceImpl::resumirCliente).toList());
        resp.put("facturas", facturas);
        return resp;
    }

    private enum Puntualidad {
        PAGADA_A_TIEMPO, PAGADA_TARDE, VENCIDA_PENDIENTE, VIGENTE_PENDIENTE
    }

    private static Puntualidad evaluarPuntualidad(Map<String, Object> factura) {
        LocalDate fechaPago = (LocalDate) factura.get("fecha_pago_total");
        if (fechaPago != null) {
            LocalDate vencimiento = (LocalDate) factura.get("fecha_vcto");
            return fechaPago.isAfter(vencimiento) ? Puntualidad.PAGADA_TARDE : Puntualidad.PAGADA_A_TIEMPO;
        }
        return "VENCIDA".equals(factura.get("situacion"))
                ? Puntualidad.VENCIDA_PENDIENTE : Puntualidad.VIGENTE_PENDIENTE;
    }

    private static Map<String, Object> resumirCliente(List<Map<String, Object>> facturas) {
        int pagadasATiempo = 0;
        int pagadasTarde = 0;
        int vencidasPendientes = 0;
        int vigentesPendientes = 0;
        for (Map<String, Object> factura : facturas) {
            switch ((Puntualidad) factura.get("puntualidad")) {
                case PAGADA_A_TIEMPO -> pagadasATiempo++;
                case PAGADA_TARDE -> pagadasTarde++;
                case VENCIDA_PENDIENTE -> vencidasPendientes++;
                case VIGENTE_PENDIENTE -> vigentesPendientes++;
            }
        }

        int evaluadas = pagadasATiempo + pagadasTarde + vencidasPendientes;
        BigDecimal porcentaje = null;
        String nivel = "SIN_DATOS_EVALUABLES";
        if (evaluadas > 0) {
            porcentaje = BigDecimal.valueOf(100L * pagadasATiempo)
                    .divide(BigDecimal.valueOf(evaluadas), 2, RoundingMode.HALF_UP);
            if (pagadasATiempo == evaluadas) {
                nivel = "PUNTUAL";
            } else {
                nivel = pagadasATiempo == 0 ? "IMPUNTUAL" : "IRREGULAR";
            }
        }

        Map<String, Object> primeraFactura = facturas.getFirst();
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("ruc", primeraFactura.get("ruc"));
        fila.put("razon_social", primeraFactura.get("razon_social"));
        fila.put("total_facturas", facturas.size());
        fila.put("facturas_evaluadas", evaluadas);
        fila.put("pagadas_a_tiempo", pagadasATiempo);
        fila.put("pagadas_tarde", pagadasTarde);
        fila.put("vencidas_pendientes", vencidasPendientes);
        fila.put("vigentes_pendientes", vigentesPendientes);
        fila.put("porcentaje_puntualidad", porcentaje);
        fila.put("nivel_pago", nivel);
        return fila;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> cobros(FiltroReporteCobrosDTO filtro) {
        validarRango(filtro.fechaInicio(), filtro.fechaFin());
        if (filtro.idCobro() != null && filtro.idCobro() <= 0) {
            throw new IllegalArgumentException("El id del cobro debe ser positivo.");
        }

        List<Map<String, Object>> resumenes = cobroDao.listarCobros(filtro);
        Map<Object, List<Map<String, Object>>> porCobro = new HashMap<>();
        if (!resumenes.isEmpty()) {
            for (Map<String, Object> abono : cobroDao.listarFacturasDelCobro(filtro)) {
                porCobro.computeIfAbsent(abono.get("id_cobro"), id -> new ArrayList<>()).add(abono);
            }
        }
        List<Map<String, Object>> datos = new ArrayList<>(resumenes.size());
        for (Map<String, Object> resumen : resumenes) {
            Map<String, Object> cobro = new LinkedHashMap<>(resumen);
            cobro.put("facturas", porCobro.getOrDefault(cobro.get("id_cobro"), List.of()));
            datos.add(cobro);
        }

        Map<String, Object> resp = rango(filtro.fechaInicio(), filtro.fechaFin());
        resp.put("totalCobros", datos.size());
        resp.put("datos", datos);
        return resp;
    }

    @Override
    public Map<String, Object> resumenFinanciero(LocalDate desde, LocalDate hasta) {
        if (desde == null) {
            throw new IllegalArgumentException("Debe indicar fechaInicio en formato YYYY-MM-DD.");
        }
        if (hasta == null) {
            throw new IllegalArgumentException("Debe indicar fechaFin en formato YYYY-MM-DD.");
        }
        validarRango(desde, hasta);

        Map<String, BigDecimal[]> porPeriodo = new TreeMap<>(); // [0]=ingresos, [1]=egresos
        for (Map<String, Object> r : reporteDao.ingresosPorMes(desde, hasta)) {
            porPeriodo.computeIfAbsent(String.valueOf(r.get("periodo")), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO})[0] = dec(r.get("total"));
        }
        var egresosPorMes = reporteDao.egresosPorMes(desde, hasta);
        boolean egresosDisponibles = egresosPorMes.isPresent();
        for (Map<String, Object> r : egresosPorMes.orElseGet(List::of)) {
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
            fila.put("egresos", egresosDisponibles ? egr : null);
            fila.put("balance", egresosDisponibles ? ing.subtract(egr) : null);
            detalle.add(fila);
        }

        Map<String, Object> resp = new LinkedHashMap<>(rango(desde, hasta));
        resp.put("totalIngresos", totalIngresos);
        resp.put("totalEgresos", egresosDisponibles ? totalEgresos : null);
        resp.put("balance", egresosDisponibles ? totalIngresos.subtract(totalEgresos) : null);
        resp.put("egresosDisponibles", egresosDisponibles);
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
