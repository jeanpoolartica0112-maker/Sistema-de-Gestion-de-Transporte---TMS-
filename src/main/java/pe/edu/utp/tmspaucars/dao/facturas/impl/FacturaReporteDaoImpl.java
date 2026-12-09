package pe.edu.utp.tmspaucars.dao.facturas.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.facturas.FacturaReporteDao;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class FacturaReporteDaoImpl implements FacturaReporteDao {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Map<String, Object>> listarFacturasListaGeneral() {
        String sql = "SELECT " +
                "f.id_factura AS idFactura, " +
                "DATE_FORMAT(f.fecha_emision, '%Y-%m-%d') AS fechaEmision, " +
                "DATE_FORMAT(f.fecha_vcto, '%Y-%m-%d') AS fechaVcto, " +
                "f.numero_factura AS numeroFactura, " +
                "f.ruc AS ruc, " +
                "c.razon_social AS razonSocial, " +
                "f.monto_total AS montoTotal, " +
                "f.detraccion AS detraccion, " +
                "DATE_FORMAT(f.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fechaRegistro " +
                "FROM facturas f " +
                "LEFT JOIN clientes c ON f.ruc = c.ruc";

        return jdbcTemplate.queryForList(sql);
    }

    @Override
    public List<Map<String, Object>> listarFacturas() {
        return jdbcTemplate.queryForList("""
                SELECT factura.*,
                       CASE WHEN factura.total_cobrado = 0 THEN 'PENDIENTE'
                            WHEN factura.total_cobrado >= factura.monto_total THEN 'COBRADO'
                            ELSE 'PARCIAL' END AS estado_cobro
                FROM (
                    SELECT f.id_factura, f.numero_factura, f.ruc, c.razon_social,
                           DATE_FORMAT(f.fecha_emision, '%Y-%m-%d') AS fecha_emision,
                           f.monto_total,
                           CASE WHEN f.detraccion REGEXP '^[0-9]+$' THEN CAST(f.detraccion AS SIGNED) END AS detraccion,
                           f.id_usuario, DATE_FORMAT(f.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fecha_registro,
                           COALESCE((
                               SELECT SUM(fn.monto_cobrado) FROM finanzas fn
                               WHERE fn.id_factura = f.id_factura AND fn.estado_cobro IN ('PARCIAL', 'COBRADO')
                           ), 0.00) AS total_cobrado
                    FROM facturas f
                    JOIN clientes c ON c.ruc = f.ruc
                    ORDER BY f.id_factura DESC LIMIT 25
                ) factura
                ORDER BY factura.id_factura DESC
                """);
    }

    @Override
    public Optional<Map<String, Object>> obtenerFactura(Integer idFactura) {
        return jdbcTemplate.queryForList("""
                SELECT f.id_factura, f.numero_factura, f.ruc, c.razon_social,
                       DATE_FORMAT(f.fecha_emision, '%Y-%m-%d') AS fecha_emision,
                       DATE_FORMAT(f.fecha_vcto, '%Y-%m-%d') AS fecha_vcto, f.monto_total,
                       CASE WHEN f.detraccion REGEXP '^[0-9]+$' THEN CAST(f.detraccion AS SIGNED) END AS detraccion,
                       f.id_usuario, DATE_FORMAT(f.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fecha_registro
                FROM facturas f
                JOIN clientes c ON c.ruc = f.ruc
                WHERE f.id_factura = ?
                """, idFactura).stream().findFirst();
    }

    @Override
    public List<Map<String, Object>> obtenerViajesFactura(Integer idFactura) {
        return jdbcTemplate.queryForList("""
                SELECT codigo_viaje, importe FROM facturas_programacion
                WHERE id_factura = ?
                ORDER BY codigo_viaje
                """, idFactura);
    }

    @Override
    public List<Map<String, Object>> listarViajesPendientes(String ruc) {
        return jdbcTemplate.queryForList("""
                SELECT p.codigo_viaje, DATE_FORMAT(p.fecha_programacion, '%Y-%m-%d') AS fecha_programacion,
                       p.tracto, p.acoplado,
                       p.origen, p.destino, p.detalle, p.monto_flete,
                       guias_viaje.n_guias, primera.ruta_imagen, c.razon_social
                FROM programacion_unidades p
                JOIN clientes c ON c.ruc = p.ruc
                JOIN (
                    SELECT codigo_viaje, MIN(id_guia) AS primera_guia,
                           GROUP_CONCAT(CONCAT(serie, '-', correlativa) ORDER BY id_guia SEPARATOR '\n') AS n_guias
                    FROM guias
                    WHERE tipo_guia = '31'
                    GROUP BY codigo_viaje
                ) guias_viaje ON guias_viaje.codigo_viaje = p.codigo_viaje
                JOIN guias primera ON primera.id_guia = guias_viaje.primera_guia
                WHERE p.ruc = ?
                  AND NOT EXISTS (SELECT 1 FROM facturas_programacion fp WHERE fp.codigo_viaje = p.codigo_viaje)
                ORDER BY p.fecha_programacion DESC, p.codigo_viaje DESC
                """, ruc);
    }
}
