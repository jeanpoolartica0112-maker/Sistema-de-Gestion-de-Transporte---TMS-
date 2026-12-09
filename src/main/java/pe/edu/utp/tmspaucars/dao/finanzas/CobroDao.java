package pe.edu.utp.tmspaucars.dao.finanzas;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroReporteCobrosDTO;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CobroDao {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    private static final String ORDEN_COBROS = " ORDER BY cb.fecha_operacion DESC, cb.id_cobro DESC";
    private static final String FACTURAS_DEL_COBRO = """
            fn.id_finanzas, fn.id_factura, f.numero_factura,
                   DATE_FORMAT(fn.fecha_abono, '%Y-%m-%d') AS fecha_abono,
                   fn.monto_cobrado, fn.monto_detraccion, fn.ajuste, fn.concepto_ajuste,
                   fn.monto_cobrado - fn.monto_detraccion + fn.ajuste AS total_neto, fn.estado_cobro
            FROM finanzas fn
            JOIN facturas f ON f.id_factura = fn.id_factura
            """;

    public List<Map<String, Object>> listarBancosActivos() {
        return jdbcTemplate.queryForList("""
                SELECT id_banco, nombre
                FROM bancos
                WHERE activo = 1
                ORDER BY nombre
                """, Map.of());
    }

    public boolean existeBancoActivo(Integer idBanco) {
        return !jdbcTemplate.queryForList("""
                SELECT id_banco FROM bancos WHERE id_banco = :idBanco AND activo = 1 FOR SHARE
                """, Map.of("idBanco", idBanco), Integer.class).isEmpty();
    }

    public Optional<Map<String, Object>> obtenerResumen(Integer idCobro) {
        String sql = consultaResumenCobros("WHERE id_cobro = :idCobro ") + " WHERE cb.id_cobro = :idCobro";
        return jdbcTemplate.queryForList(sql, Map.of("idCobro", idCobro)).stream().findFirst();
    }

    public List<Map<String, Object>> listarCobros() {
        String sql = consultaResumenCobros("WHERE id_cobro IS NOT NULL ") + ORDEN_COBROS;
        return jdbcTemplate.queryForList(sql, Map.of());
    }

    public List<Map<String, Object>> listarCobros(FiltroReporteCobrosDTO filtro) {
        var parametros = new MapSqlParameterSource();
        String condiciones = filtrarReporteCobros(filtro, parametros);
        String abonos = "WHERE id_cobro IN (SELECT cb.id_cobro FROM cobros cb "
                + "JOIN clientes c ON c.ruc = cb.ruc " + condiciones + ") ";
        String sql = consultaResumenCobros(abonos) + condiciones + ORDEN_COBROS;
        return jdbcTemplate.queryForList(sql, parametros);
    }

    private static String consultaResumenCobros(String filtroAbonos) {
        return """
                SELECT cb.id_cobro, cb.numero_operacion,
                       DATE_FORMAT(cb.fecha_operacion, '%Y-%m-%d') AS fecha_operacion,
                       cb.ruc, c.razon_social, cb.moneda, cb.medio_pago, cb.id_banco,
                       b.nombre AS banco, cb.referencia_voucher, cb.id_usuario,
                       DATE_FORMAT(cb.fecha_registro, '%Y-%m-%dT%H:%i:%s') AS fecha_registro,
                       cb.monto_recibido,
                       CASE WHEN cb.monto_recibido < 0 THEN 'PAGO' ELSE 'INGRESO' END AS tipo_movimiento,
                       COALESCE(totales.cantidad_facturas, 0) AS cantidad_facturas,
                       COALESCE(totales.monto_cobrado, 0.00) AS monto_cobrado,
                       COALESCE(totales.total_detraccion, 0.00) AS total_detraccion,
                       COALESCE(totales.total_ajuste, 0.00) AS total_ajuste,
                       COALESCE(totales.descuento_total, 0.00) AS descuento_total
                FROM cobros cb
                JOIN clientes c ON c.ruc = cb.ruc
                LEFT JOIN bancos b ON b.id_banco = cb.id_banco
                LEFT JOIN (
                    SELECT id_cobro, COUNT(DISTINCT id_factura) AS cantidad_facturas,
                           SUM(monto_cobrado) AS monto_cobrado,
                           SUM(monto_detraccion) AS total_detraccion,
                           SUM(ajuste) AS total_ajuste,
                           SUM(monto_detraccion + CASE WHEN ajuste < 0 THEN -ajuste ELSE 0.00 END) AS descuento_total
                    FROM finanzas
                """ + filtroAbonos + """
                    GROUP BY id_cobro
                ) totales ON totales.id_cobro = cb.id_cobro
                """;
    }

    public List<Map<String, Object>> listarFacturasDelCobro(Integer idCobro) {
        return jdbcTemplate.queryForList("SELECT " + FACTURAS_DEL_COBRO + """
                WHERE fn.id_cobro = :idCobro
                ORDER BY fn.id_finanzas
                """, Map.of("idCobro", idCobro));
    }

    public List<Map<String, Object>> listarFacturasDelCobro(FiltroReporteCobrosDTO filtro) {
        var parametros = new MapSqlParameterSource();
        String sql = "SELECT fn.id_cobro, " + FACTURAS_DEL_COBRO + """
                JOIN cobros cb ON cb.id_cobro = fn.id_cobro
                JOIN clientes c ON c.ruc = cb.ruc
                """ + filtrarReporteCobros(filtro, parametros) + ORDEN_COBROS + ", fn.id_finanzas";
        return jdbcTemplate.queryForList(sql, parametros);
    }

    private static String filtrarReporteCobros(FiltroReporteCobrosDTO filtro, MapSqlParameterSource parametros) {
        StringBuilder sql = new StringBuilder(" WHERE 1=1 ");
        if (filtro.idCobro() != null) {
            sql.append(" AND cb.id_cobro = :idCobro ");
            parametros.addValue("idCobro", filtro.idCobro());
        }
        if (filtro.ruc() != null && !filtro.ruc().isBlank()) {
            sql.append(" AND cb.ruc = :ruc ");
            parametros.addValue("ruc", filtro.ruc().strip());
        }
        if (filtro.razonSocial() != null && !filtro.razonSocial().isBlank()) {
            sql.append(" AND c.razon_social LIKE :razonSocial ");
            parametros.addValue("razonSocial", "%" + filtro.razonSocial().strip() + "%");
        }
        if (filtro.fechaInicio() != null) {
            sql.append(" AND cb.fecha_operacion >= :fechaInicio ");
            parametros.addValue("fechaInicio", filtro.fechaInicio());
        }
        if (filtro.fechaFin() != null) {
            sql.append(" AND cb.fecha_operacion <= :fechaFin ");
            parametros.addValue("fechaFin", filtro.fechaFin());
        }
        return sql.toString();
    }

    public Integer insertarCobro(CobroRequestDTO datos) {
        var parametros = new MapSqlParameterSource()
                .addValue("ruc", datos.ruc())
                .addValue("fechaOperacion", datos.fechaOperacion())
                .addValue("moneda", datos.moneda())
                .addValue("medioPago", datos.medioPago())
                .addValue("idBanco", datos.idBanco())
                .addValue("numeroOperacion", datos.numeroOperacion())
                .addValue("montoRecibido", datos.montoRecibido())
                .addValue("referenciaVoucher", datos.referenciaVoucher())
                .addValue("idUsuario", datos.idUsuario());
        var clave = new GeneratedKeyHolder();
        jdbcTemplate.update("""
                INSERT INTO cobros (ruc, fecha_operacion, moneda, medio_pago, id_banco,
                                    numero_operacion, monto_recibido, referencia_voucher, id_usuario)
                VALUES (:ruc, :fechaOperacion, :moneda, :medioPago, :idBanco,
                        :numeroOperacion, :montoRecibido, :referenciaVoucher, :idUsuario)
                """, parametros, clave, new String[]{"id_cobro"});
        return Objects.requireNonNull(clave.getKey(), "MySQL no devolvió el identificador del cobro.").intValue();
    }
}
