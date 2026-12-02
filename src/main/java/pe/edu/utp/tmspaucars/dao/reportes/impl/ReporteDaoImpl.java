package pe.edu.utp.tmspaucars.dao.reportes.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.reportes.ReporteDao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ReporteDaoImpl implements ReporteDao {

    private final JdbcTemplate jdbcTemplate;

    // Un viaje se considera "despachado" cuando ya salió: EN_RUTA o ENTREGADO
    private static final String ESTADOS_DESPACHADO = "('EN_RUTA','ENTREGADO')";

    // ---------- helpers (las columnas son constantes internas, nunca input del usuario) ----------
    private static void filtroFecha(StringBuilder sql, List<Object> params, String columna,
                                    LocalDate desde, LocalDate hasta) {
        if (desde != null) {
            sql.append(" AND ").append(columna).append(" >= ? ");
            params.add(desde);
        }
        if (hasta != null) {
            sql.append(" AND ").append(columna).append(" <= ? ");
            params.add(hasta);
        }
    }

    // Para columnas DATETIME: el día "hasta" se incluye completo
    private static void filtroFechaHora(StringBuilder sql, List<Object> params, String columna,
                                        LocalDate desde, LocalDate hasta) {
        if (desde != null) {
            sql.append(" AND ").append(columna).append(" >= ? ");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            sql.append(" AND ").append(columna).append(" < ? ");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
    }

    private static void filtroLike(StringBuilder sql, List<Object> params, String columna, String valor) {
        if (valor != null && !valor.isBlank()) {
            sql.append(" AND ").append(columna).append(" LIKE ? ");
            params.add("%" + valor.trim() + "%");
        }
    }

    private List<Map<String, Object>> consultar(StringBuilder sql, List<Object> params) {
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    @Override
    public List<Map<String, Object>> despachosPorRuta(LocalDate desde, LocalDate hasta, String origen, String destino) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.origen AS origen,
                   p.destino AS destino,
                   COUNT(*) AS totalViajes,
                   COUNT(DISTINCT p.tracto) AS unidadesDistintas,
                   COALESCE(SUM(p.monto_flete), 0) AS montoFlete
            FROM programacion_unidades p
            WHERE p.estado_programacion IN """ + ESTADOS_DESPACHADO + " ");
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        filtroLike(sql, params, "p.origen", origen);
        filtroLike(sql, params, "p.destino", destino);
        sql.append(" GROUP BY p.origen, p.destino ORDER BY totalViajes DESC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> despachosPorRutaYUnidad(LocalDate desde, LocalDate hasta, String origen, String destino) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.origen AS origen,
                   p.destino AS destino,
                   p.tracto AS placa,
                   COUNT(*) AS totalViajes,
                   COALESCE(SUM(p.monto_flete), 0) AS montoFlete,
                   DATE_FORMAT(MAX(p.fecha_programacion), '%d-%m-%Y') AS ultimoDespacho
            FROM programacion_unidades p
            WHERE p.estado_programacion IN """ + ESTADOS_DESPACHADO + " ");
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        filtroLike(sql, params, "p.origen", origen);
        filtroLike(sql, params, "p.destino", destino);
        sql.append(" GROUP BY p.origen, p.destino, p.tracto ORDER BY p.origen, p.destino, totalViajes DESC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> resumenViajesPorEstado(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.estado_programacion AS estado,
                   COUNT(*) AS cantidad,
                   COALESCE(SUM(p.monto_flete), 0) AS montoFlete
            FROM programacion_unidades p
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        sql.append(" GROUP BY p.estado_programacion ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> detalleViajes(String estado, LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.codigo_viaje AS codigoViaje,
                   DATE_FORMAT(p.fecha_programacion, '%d-%m-%Y') AS fechaProgramacion,
                   c.razon_social AS cliente,
                   p.tracto AS placa,
                   p.acoplado AS acoplado,
                   CONCAT(co.nombres, ' ', co.apellidos) AS conductor,
                   p.origen AS origen,
                   p.destino AS destino,
                   p.estado_programacion AS estado,
                   p.monto_flete AS montoFlete,
                   p.incidencia AS incidencia
            FROM programacion_unidades p
            JOIN clientes c ON c.ruc = p.ruc
            JOIN conductores co ON co.id_conductor = p.id_conductor
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        if (estado != null && !estado.isBlank()) {
            sql.append(" AND p.estado_programacion = ? ");
            params.add(estado);
        }
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        sql.append(" ORDER BY p.fecha_programacion DESC, p.codigo_viaje DESC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> facturasPorCobrar(String filtroCliente, boolean soloVencidas) {
        StringBuilder sql = new StringBuilder("""
            SELECT f.id_factura AS idFactura,
                   f.numero_factura AS numeroFactura,
                   f.ruc AS ruc,
                   c.razon_social AS razonSocial,
                   f.fecha_emision AS fechaEmision,
                   f.fecha_vcto AS fechaVcto,
                   c.dias_credito AS diasCredito,
                   f.monto_total AS montoTotal,
                   COALESCE(SUM(fi.monto_cobrado), 0) AS montoCobrado,
                   f.monto_total - COALESCE(SUM(fi.monto_cobrado), 0) AS saldo,
                   DATEDIFF(CURDATE(), f.fecha_vcto) AS diasVencido,
                   CASE WHEN f.fecha_vcto < CURDATE() THEN 'VENCIDA' ELSE 'VIGENTE' END AS situacion,
                   f.detraccion AS detraccion
            FROM facturas f
            LEFT JOIN clientes c ON c.ruc = f.ruc
            LEFT JOIN finanzas fi ON fi.id_factura = f.id_factura
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        if (filtroCliente != null && !filtroCliente.isBlank()) {
            sql.append(" AND (f.ruc LIKE ? OR c.razon_social LIKE ?) ");
            String like = "%" + filtroCliente.trim() + "%";
            params.add(like);
            params.add(like);
        }
        sql.append(" ").append("""
            GROUP BY f.id_factura, f.numero_factura, f.ruc, c.razon_social, f.fecha_emision,
                     f.fecha_vcto, c.dias_credito, f.monto_total, f.detraccion
            HAVING saldo > 0 """);
        if (soloVencidas) {
            sql.append(" AND diasVencido > 0 ");
        }
        sql.append(" ORDER BY f.fecha_vcto ASC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> facturasPorPagar(String filtroProveedor, boolean soloVencidas) {
        StringBuilder sql = new StringBuilder("""
            SELECT e.id_egreso AS idEgreso,
                   e.numero_documento AS numeroDocumento,
                   e.proveedor AS proveedor,
                   e.concepto AS concepto,
                   e.categoria AS categoria,
                   e.fecha_emision AS fechaEmision,
                   e.fecha_vcto AS fechaVcto,
                   DATEDIFF(e.fecha_vcto, e.fecha_emision) AS diasCredito,
                   e.monto_total AS montoTotal,
                   e.monto_pagado AS montoPagado,
                   e.monto_total - e.monto_pagado AS saldo,
                   DATEDIFF(CURDATE(), e.fecha_vcto) AS diasVencido,
                   CASE WHEN e.fecha_vcto < CURDATE() THEN 'VENCIDA' ELSE 'VIGENTE' END AS situacion
            FROM egresos e
            WHERE e.monto_total - e.monto_pagado > 0 """);
        List<Object> params = new ArrayList<>();
        filtroLike(sql, params, "e.proveedor", filtroProveedor);
        if (soloVencidas) {
            sql.append(" AND e.fecha_vcto < CURDATE() ");
        }
        sql.append(" ORDER BY e.fecha_vcto ASC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> ingresosPorMes(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("""
            SELECT DATE_FORMAT(fi.fecha_registro, '%Y-%m') AS periodo,
                   COALESCE(SUM(fi.monto_cobrado), 0) AS total
            FROM finanzas fi
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtroFechaHora(sql, params, "fi.fecha_registro", desde, hasta);
        sql.append(" GROUP BY DATE_FORMAT(fi.fecha_registro, '%Y-%m') ORDER BY periodo ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> egresosPorMes(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("""
            SELECT DATE_FORMAT(e.fecha_pago, '%Y-%m') AS periodo,
                   COALESCE(SUM(e.monto_pagado), 0) AS total
            FROM egresos e
            WHERE e.fecha_pago IS NOT NULL """);
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "e.fecha_pago", desde, hasta);
        sql.append(" GROUP BY DATE_FORMAT(e.fecha_pago, '%Y-%m') ORDER BY periodo ");
        return consultar(sql, params);
    }

    private static final String METRICAS_VIAJES = """
            COUNT(*) AS totalViajes,
            SUM(CASE WHEN p.estado_programacion = 'ENTREGADO' THEN 1 ELSE 0 END) AS entregados,
            SUM(CASE WHEN p.estado_programacion = 'EN_RUTA' THEN 1 ELSE 0 END) AS enRuta,
            SUM(CASE WHEN p.estado_programacion = 'PROGRAMADO' THEN 1 ELSE 0 END) AS programados,
            SUM(CASE WHEN p.estado_programacion = 'CANCELADO' THEN 1 ELSE 0 END) AS cancelados,
            COALESCE(SUM(CASE WHEN p.estado_programacion = 'ENTREGADO' THEN p.monto_flete END), 0) AS fleteEntregado,
            DATE_FORMAT(MAX(p.fecha_programacion), '%d-%m-%Y') AS ultimoViaje
            """;

    @Override
    public List<Map<String, Object>> productividadPorUnidad(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("SELECT p.tracto AS placa, u.tipo AS tipo, " + METRICAS_VIAJES + """
            FROM programacion_unidades p
            LEFT JOIN unidades u ON u.placa = p.tracto
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        sql.append(" GROUP BY p.tracto, u.tipo ORDER BY entregados DESC, totalViajes DESC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> productividadPorConductor(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder(
                "SELECT co.id_conductor AS idConductor, CONCAT(co.nombres, ' ', co.apellidos) AS conductor, "
                        + METRICAS_VIAJES + """
            FROM programacion_unidades p
            JOIN conductores co ON co.id_conductor = p.id_conductor
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "p.fecha_programacion", desde, hasta);
        sql.append(" GROUP BY co.id_conductor, co.nombres, co.apellidos ORDER BY entregados DESC, totalViajes DESC ");
        return consultar(sql, params);
    }
}
