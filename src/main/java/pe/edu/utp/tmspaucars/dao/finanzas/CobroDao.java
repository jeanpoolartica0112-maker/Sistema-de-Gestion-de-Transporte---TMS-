package pe.edu.utp.tmspaucars.dao.finanzas;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Repository
@RequiredArgsConstructor
public class CobroDao {
    private final NamedParameterJdbcTemplate jdbcTemplate;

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
