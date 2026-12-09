package pe.edu.utp.tmspaucars.dao.reportes.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.programacion.FiltrosProgramacionSql;
import pe.edu.utp.tmspaucars.dao.reportes.ReporteDao;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroReporteProgramacionDTO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ReporteDaoImpl implements ReporteDao {

    private final JdbcTemplate jdbcTemplate;

    // Un viaje se considera "despachado" cuando ya salió: EN_RUTA o ENTREGADO
    private static final String ESTADOS_DESPACHADO = "('EN_RUTA','ENTREGADO')";
    private static final int MYSQL_TABLA_INEXISTENTE = 1146;

    private static final String BASE_REPORTE_PROGRAMACION = """
            FROM programacion_unidades p
            JOIN clientes c ON c.ruc = p.ruc
            JOIN conductores co ON co.id_conductor = p.id_conductor
            """;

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
    public List<Map<String, Object>> resumenViajesPorEstado(FiltroReporteProgramacionDTO filtro) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.estado_programacion AS estado,
                   COUNT(*) AS cantidad,
                   COALESCE(SUM(p.monto_flete), 0) AS montoFlete
            """ + BASE_REPORTE_PROGRAMACION);
        List<Object> params = filtrarViajes(sql, filtro, null);
        sql.append(" GROUP BY p.estado_programacion ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> detalleViajes(FiltroReporteProgramacionDTO filtro) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.codigo_viaje AS codigoViaje,
                   DATE_FORMAT(p.fecha_programacion, '%d-%m-%Y') AS fechaProgramacion,
                   c.razon_social AS cliente,
                   p.tracto AS placa,
                   p.acoplado AS acoplado,
                   CONCAT(co.nombres, ' ', co.apellidos) AS conductor,
                   p.origen AS origen,
                   p.destino AS destino,
                   p.detalle AS detalle,
                   p.estado_programacion AS estado,
                   p.monto_flete AS montoFlete,
                   (
                       SELECT GROUP_CONCAT(DISTINCT f.numero_factura ORDER BY f.numero_factura SEPARATOR ', ')
                       FROM facturas_programacion fp
                       JOIN facturas f ON f.id_factura = fp.id_factura
                       WHERE fp.codigo_viaje = p.codigo_viaje
                   ) AS numeroFactura
            """ + BASE_REPORTE_PROGRAMACION);
        List<Object> params = filtrarViajes(sql, filtro, filtro.estado());
        sql.append(" ORDER BY p.fecha_programacion DESC, p.codigo_viaje DESC ");
        return consultar(sql, params);
    }

    @Override
    public List<Map<String, Object>> incidenciasViajes(FiltroReporteProgramacionDTO filtro) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.codigo_viaje AS codigoViaje,
                   p.tracto AS tracto,
                   p.acoplado AS acoplado,
                   (
                       SELECT GROUP_CONCAT(CONCAT(g.serie, '-', g.correlativa) ORDER BY g.id_guia SEPARATOR ', ')
                       FROM guias g
                       WHERE g.codigo_viaje = p.codigo_viaje AND g.tipo_guia = '31'
                   ) AS guiaTransportista,
                   h.incidencias AS incidencia
            """ + BASE_REPORTE_PROGRAMACION + """
            JOIN historial_programacion h ON h.codigo_viaje = p.codigo_viaje
            """);
        List<Object> params = filtrarViajes(sql, filtro, filtro.estado());
        sql.append(" ORDER BY p.fecha_programacion DESC, p.codigo_viaje DESC, h.fecha_hora, h.id_historial ");
        return consultar(sql, params);
    }

    private static List<Object> filtrarViajes(StringBuilder sql, FiltroReporteProgramacionDTO filtro, String estado) {
        sql.append(" WHERE 1=1 ");
        List<Object> params = FiltrosProgramacionSql.aplicar(sql, filtro.comoFiltroViaje(estado));
        filtroLike(sql, params, "CONCAT(p.origen, ' - ', p.destino)", filtro.ruta());
        return params;
    }

    @Override
    public List<Map<String, Object>> facturasPorCobrar(FiltroFacturasPendientesDTO filtro, String vencimiento, String estado) {
        StringBuilder sql = new StringBuilder("""
            SELECT documentos.* FROM (
            SELECT abonos.id_finanzas,
                   f.id_factura,
                   f.numero_factura,
                   f.fecha_emision,
                   f.fecha_vcto,
                   f.ruc AS ruc,
                   c.razon_social,
                   f.monto_total AS total_factura,
                   COALESCE(abonos.totalCobrado, 0) AS total_cobrado,
                   f.monto_total - COALESCE(abonos.totalCobrado, 0) AS saldo,
                   CASE WHEN COALESCE(abonos.totalCobrado, 0) >= f.monto_total THEN 1 ELSE 0 END AS status_factura,
                   DATEDIFF(f.fecha_vcto, CURDATE()) AS dias_vcto,
                   CASE WHEN COALESCE(abonos.totalCobrado, 0) = 0 THEN 'PENDIENTE'
                        WHEN abonos.totalCobrado >= f.monto_total THEN 'COBRADO'
                        ELSE 'PARCIAL' END AS estado_cobro,
                   c.dias_credito,
                   CASE WHEN f.fecha_vcto < CURDATE() THEN 'VENCIDA' ELSE 'VIGENTE' END AS situacion,
                   f.detraccion AS detraccion
            FROM facturas f
            LEFT JOIN clientes c ON c.ruc = f.ruc
            LEFT JOIN (
                SELECT id_factura, MAX(id_finanzas) AS id_finanzas,
                       SUM(CASE WHEN estado_cobro IN ('PARCIAL', 'COBRADO')
                                THEN monto_cobrado ELSE 0 END) AS totalCobrado
                FROM finanzas
                GROUP BY id_factura
            ) abonos ON abonos.id_factura = f.id_factura
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtrarClienteFactura(sql, params, filtro);
        return consultarFacturas(sql, params, filtro, vencimiento, estado, true);
    }

    @Override
    public List<Map<String, Object>> facturasComportamientoPago(FiltroFacturasPendientesDTO filtro,
                                                                String vencimiento, String estado) {
        StringBuilder sql = new StringBuilder("""
                WITH documentos AS (
                    SELECT f.id_factura, f.numero_factura, f.ruc, c.razon_social,
                           f.fecha_emision, f.fecha_vcto, f.monto_total AS total_factura,
                           CASE WHEN f.fecha_vcto < CURDATE() THEN 'VENCIDA' ELSE 'VIGENTE' END AS situacion
                    FROM facturas f
                    JOIN clientes c ON c.ruc = f.ruc
                    WHERE f.monto_total > 0
                """);
        List<Object> params = new ArrayList<>();
        filtrarClienteFactura(sql, params, filtro);
        filtroFechaFactura(sql, params, filtro, "f.fecha_emision", "f.fecha_vcto");
        sql.append("""
                ), abonos_acumulados AS (
                    SELECT d.id_factura, d.total_factura, a.fecha_abono, a.monto_cobrado,
                           SUM(a.monto_cobrado) OVER (
                               PARTITION BY d.id_factura ORDER BY a.fecha_abono, a.id_finanzas
                               ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                           ) AS acumulado
                    FROM documentos d
                    JOIN finanzas a ON a.id_factura = d.id_factura
                    WHERE a.estado_cobro IN ('PARCIAL', 'COBRADO') AND a.fecha_abono <= CURDATE()
                ), abonos AS (
                    SELECT id_factura, SUM(monto_cobrado) AS total_cobrado,
                           MIN(CASE WHEN acumulado >= total_factura THEN fecha_abono END) AS fecha_pago_total
                    FROM abonos_acumulados
                    GROUP BY id_factura
                ), pagos AS (
                    SELECT d.*, COALESCE(a.total_cobrado, 0) AS total_cobrado,
                           d.total_factura - COALESCE(a.total_cobrado, 0) AS saldo,
                           CASE WHEN COALESCE(a.total_cobrado, 0) = 0 THEN 'PENDIENTE'
                                WHEN a.total_cobrado >= d.total_factura THEN 'COBRADO'
                                ELSE 'PARCIAL' END AS estado_cobro,
                           CASE WHEN a.total_cobrado >= d.total_factura THEN a.fecha_pago_total END AS fecha_pago_total
                    FROM documentos d
                    LEFT JOIN abonos a ON a.id_factura = d.id_factura
                )
                SELECT * FROM pagos WHERE 1=1
                """);
        filtroSituacionFactura(sql, params, "situacion", vencimiento);
        if (estado != null) {
            sql.append(" AND estado_cobro = ? ");
            params.add(estado);
        }
        sql.append(" ORDER BY razon_social, ruc, fecha_vcto, id_factura ");
        return consultarConFechas(sql, params, "fecha_emision", "fecha_vcto", "fecha_pago_total");
    }

    private static void filtrarClienteFactura(StringBuilder sql, List<Object> params, FiltroFacturasPendientesDTO filtro) {
        if (filtro.filtro() != null && !filtro.filtro().isBlank()) {
            sql.append(" AND (f.ruc LIKE ? OR c.razon_social LIKE ?) ");
            String like = "%" + filtro.filtro().strip() + "%";
            params.add(like);
            params.add(like);
        }
        filtroLike(sql, params, "c.razon_social", filtro.razonSocial());
    }

    @Override
    public List<Map<String, Object>> facturasPorPagar(FiltroFacturasPendientesDTO filtro, String vencimiento, String estado) {
        StringBuilder sql = new StringBuilder("""
            SELECT documentos.* FROM (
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
                   CASE WHEN e.monto_pagado = 0 THEN 'PENDIENTE'
                        WHEN e.monto_pagado >= e.monto_total THEN 'PAGADO'
                        ELSE 'PARCIAL' END AS estadoCobro,
                   DATEDIFF(CURDATE(), e.fecha_vcto) AS diasVencido,
                   CASE WHEN e.fecha_vcto < CURDATE() THEN 'VENCIDA' ELSE 'VIGENTE' END AS situacion
            FROM egresos e
            WHERE 1=1 """);
        List<Object> params = new ArrayList<>();
        filtroLike(sql, params, "e.proveedor", filtro.filtro());
        filtroLike(sql, params, "e.proveedor", filtro.razonSocial());
        return consultarFacturas(sql, params, filtro, vencimiento, estado, false);
    }

    private List<Map<String, Object>> consultarFacturas(StringBuilder sql, List<Object> params,
                                                        FiltroFacturasPendientesDTO filtro, String vencimiento,
                                                        String estado, boolean porCobrar) {
        String fechaEmision = porCobrar ? "fecha_emision" : "fechaEmision";
        String fechaVcto = porCobrar ? "fecha_vcto" : "fechaVcto";
        String estadoCobro = porCobrar ? "estado_cobro" : "estadoCobro";
        sql.append(" ) documentos WHERE 1=1 ");
        filtroFechaFactura(sql, params, filtro, "documentos." + fechaEmision, "documentos." + fechaVcto);
        filtroSituacionFactura(sql, params, "documentos.situacion", vencimiento);
        if (estado == null) {
            sql.append(" AND documentos.saldo > 0 ");
        } else {
            sql.append(" AND documentos.").append(estadoCobro).append(" = ? ");
            params.add(estado);
        }
        sql.append(" ORDER BY documentos.").append(fechaVcto).append(" ASC ");
        return consultarConFechas(sql, params, fechaEmision, fechaVcto);
    }

    private static void filtroFechaFactura(StringBuilder sql, List<Object> params, FiltroFacturasPendientesDTO filtro,
                                           String fechaEmision, String fechaVcto) {
        String columna = filtro.tipoFecha() == FiltroFacturasPendientesDTO.TipoFecha.EMISION ? fechaEmision : fechaVcto;
        filtroFecha(sql, params, columna, filtro.fechaInicio(), filtro.fechaFin());
    }

    private static void filtroSituacionFactura(StringBuilder sql, List<Object> params, String columna, String situacion) {
        if (situacion != null) {
            sql.append(" AND ").append(columna).append(" = ? ");
            params.add(situacion);
        }
    }

    private List<Map<String, Object>> consultarConFechas(StringBuilder sql, List<Object> params, String... fechas) {
        ColumnMapRowMapper mapper = new ColumnMapRowMapper();
        return jdbcTemplate.query(sql.toString(), (fila, numeroFila) -> {
            Map<String, Object> documento = mapper.mapRow(fila, numeroFila);
            for (String fecha : fechas) {
                documento.put(fecha, fila.getObject(fecha, LocalDate.class));
            }
            return documento;
        }, params.toArray());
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
    public Optional<List<Map<String, Object>>> egresosPorMes(LocalDate desde, LocalDate hasta) {
        StringBuilder sql = new StringBuilder("""
            SELECT DATE_FORMAT(e.fecha_pago, '%Y-%m') AS periodo,
                   COALESCE(SUM(e.monto_pagado), 0) AS total
            FROM egresos e
            WHERE e.fecha_pago IS NOT NULL """);
        List<Object> params = new ArrayList<>();
        filtroFecha(sql, params, "e.fecha_pago", desde, hasta);
        sql.append(" GROUP BY DATE_FORMAT(e.fecha_pago, '%Y-%m') ORDER BY periodo ");
        try {
            return Optional.of(consultar(sql, params));
        } catch (BadSqlGrammarException e) {
            if (e.getSQLException().getErrorCode() == MYSQL_TABLA_INEXISTENTE) {
                return Optional.empty();
            }
            throw e;
        }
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
