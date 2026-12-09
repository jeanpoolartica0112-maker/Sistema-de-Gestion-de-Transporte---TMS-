package pe.edu.utp.tmspaucars.dao.finanzas.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.finanzas.FinanzasReporteDao;

import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class FinanzasReporteDaoImpl implements FinanzasReporteDao {

    private final JdbcTemplate jdbcTemplate;

    private static final String TOTALES_POR_FACTURA = """
            LEFT JOIN (
                SELECT id_factura, MAX(id_finanzas) AS id_finanzas,
                       SUM(CASE WHEN estado_cobro IN ('PARCIAL', 'COBRADO')
                                THEN monto_cobrado ELSE 0.00 END) AS total_cobrado,
                       SUM(CASE WHEN estado_cobro IN ('PARCIAL', 'COBRADO')
                                THEN monto_detraccion ELSE 0.00 END) AS monto_detraccion,
                       SUM(CASE WHEN estado_cobro IN ('PARCIAL', 'COBRADO')
                                THEN ajuste ELSE 0.00 END) AS ajuste
                FROM finanzas
                GROUP BY id_factura
            ) abonos ON abonos.id_factura = f.id_factura
            """;

    @Override
    public List<Map<String, Object>> listarFinanzasListaGeneral() {
        String sql = """
            SELECT 
                f.id_finanzas AS idFinanzas,
                fa.numero_factura AS numeroFactura,
                c.ruc AS ruc,
                c.razon_social AS razonSocial,
                pu.origen AS origen,
                pu.destino AS destino,
                f.monto_cobrado AS montoCobrado,
                f.estado_cobro AS estadoCobro,
                DATE_FORMAT(f.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fechaRegistro
            FROM finanzas f
            LEFT JOIN facturas fa ON f.id_factura = fa.id_factura
            LEFT JOIN clientes c ON fa.ruc = c.ruc
            LEFT JOIN facturas_programacion fp ON fa.id_factura = fp.id_factura
            LEFT JOIN programacion_unidades pu ON fp.codigo_viaje = pu.codigo_viaje
            """;
        return jdbcTemplate.queryForList(sql);
    }

    @Override
    public List<Map<String, Object>> listarFinanzasPorFactura() {
        return jdbcTemplate.queryForList("""
                SELECT abonos.id_finanzas, f.id_factura, f.numero_factura,
                       DATE_FORMAT(f.fecha_emision, '%Y-%m-%d') AS fecha_emision,
                       DATE_FORMAT(f.fecha_vcto, '%Y-%m-%d') AS fecha_vcto,
                       f.ruc, c.razon_social, f.monto_total AS total_factura,
                       COALESCE(abonos.total_cobrado, 0.00) AS total_cobrado,
                       f.monto_total - COALESCE(abonos.total_cobrado, 0.00) AS saldo,
                       COALESCE(abonos.total_cobrado, 0.00) >= f.monto_total AS status_factura,
                       CASE WHEN COALESCE(abonos.total_cobrado, 0.00) = 0 THEN 'PENDIENTE'
                            WHEN abonos.total_cobrado >= f.monto_total THEN 'COBRADO'
                            ELSE 'PARCIAL' END AS estado_cobro,
                       DATEDIFF(f.fecha_vcto, CURRENT_DATE) AS dias_vcto
                FROM facturas f
                JOIN clientes c ON c.ruc = f.ruc
                """ + TOTALES_POR_FACTURA + """
                ORDER BY f.fecha_emision DESC, f.id_factura DESC
                """);
    }

    @Override
    public List<Map<String, Object>> listarFacturasPendientes(String ruc) {
        return jdbcTemplate.queryForList("""
                SELECT abonos.id_finanzas, f.id_factura, f.numero_factura, f.monto_total AS total_factura,
                       CASE WHEN f.detraccion REGEXP '^[0-9]+$' THEN CAST(f.detraccion AS SIGNED) END AS detraccion,
                       COALESCE(abonos.monto_detraccion, 0.00) AS monto_detraccion,
                       COALESCE(abonos.ajuste, 0.00) AS ajuste,
                       COALESCE(abonos.total_cobrado, 0.00) AS total_cobrado,
                       f.monto_total - COALESCE(abonos.total_cobrado, 0.00) AS saldo
                FROM facturas f
                """ + TOTALES_POR_FACTURA + """
                WHERE f.ruc = ? AND COALESCE(abonos.total_cobrado, 0.00) < f.monto_total
                ORDER BY f.fecha_emision DESC, f.id_factura DESC
                """, ruc);
    }

    @Override
    public List<Map<String, Object>> listarAbonos(Integer idFactura) {
        return jdbcTemplate.queryForList("""
                SELECT fn.id_finanzas, DATE_FORMAT(fn.fecha_abono, '%Y-%m-%d') AS fecha_abono,
                       fn.monto_cobrado, fn.estado_cobro,
                       fn.id_usuario, DATE_FORMAT(fn.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fecha_registro,
                       fn.id_cobro, fn.monto_detraccion,
                       fn.ajuste, fn.concepto_ajuste, cb.medio_pago, cb.moneda, cb.id_banco,
                       b.nombre AS banco, cb.numero_operacion, cb.referencia_voucher
                FROM finanzas fn
                LEFT JOIN cobros cb ON cb.id_cobro = fn.id_cobro
                LEFT JOIN bancos b ON b.id_banco = cb.id_banco
                WHERE fn.id_factura = ?
                ORDER BY fn.fecha_abono, fn.id_finanzas
                """, idFactura);
    }
}

