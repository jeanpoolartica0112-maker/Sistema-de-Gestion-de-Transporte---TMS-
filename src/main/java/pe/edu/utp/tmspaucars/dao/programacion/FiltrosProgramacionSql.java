package pe.edu.utp.tmspaucars.dao.programacion;

import com.google.common.base.Preconditions;
import org.apache.commons.lang3.StringUtils;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroViajeDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FiltrosProgramacionSql {
    private FiltrosProgramacionSql() {}

    public static List<Object> aplicar(StringBuilder sql, FiltroViajeDTO filtro) {
        Preconditions.checkArgument(filtro.fechaInicio() == null || filtro.fechaFin() == null
                        || !filtro.fechaInicio().isAfter(filtro.fechaFin()),
                "La fecha de inicio no puede ser posterior a la fecha fin.");

        List<Object> parametros = new ArrayList<>();
        String estado = StringUtils.replaceChars(StringUtils.strip(filtro.estado()), ' ', '_');
        agregarCoincidencia(sql, parametros, "p.estado_programacion", estado);
        agregarCoincidencia(sql, parametros, "p.tracto", StringUtils.firstNonBlank(filtro.tracto(), filtro.placa()));
        agregarCoincidencia(sql, parametros, "p.acoplado", filtro.acoplado());
        agregarCoincidencia(sql, parametros, "p.origen", filtro.origen());
        agregarCoincidencia(sql, parametros, "p.destino", filtro.destino());
        agregarCoincidencia(sql, parametros, "c.razon_social", filtro.razonSocial());
        agregarCoincidencia(sql, parametros, "CONCAT_WS(' ', co.nombres, co.apellidos)", filtro.nombreConductor());
        if (filtro.fechaInicio() != null) {
            sql.append(" AND p.fecha_programacion >= ? ");
            parametros.add(filtro.fechaInicio());
        }
        if (filtro.fechaFin() != null) {
            sql.append(" AND p.fecha_programacion <= ? ");
            parametros.add(filtro.fechaFin());
        }
        return parametros;
    }

    private static void agregarCoincidencia(StringBuilder sql, List<Object> parametros, String campo, String valor) {
        if (valor != null && !valor.isBlank()) {
            sql.append(" AND UPPER(").append(campo).append(") LIKE ? ");
            parametros.add("%" + valor.strip().toUpperCase(Locale.ROOT) + "%");
        }
    }
}
