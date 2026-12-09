package pe.edu.utp.tmspaucars.dao.programacion;

import com.google.common.collect.Lists;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class HistorialProgramacionDao {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public boolean existePorViaje(Integer codigoViaje) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM historial_programacion WHERE codigo_viaje = :codigoViaje
                )
                """, Map.of("codigoViaje", codigoViaje), Boolean.class));
    }

    public boolean agregarIncidencia(Integer codigoViaje, String incidencia, Integer idUsuario) {
        int filasInsertadas = jdbcTemplate.update("""
                INSERT INTO historial_programacion (codigo_viaje, estado, incidencias, fecha_hora, id_usuario)
                SELECT p.codigo_viaje, p.estado_programacion, :incidencia, CURRENT_TIMESTAMP, u.id_usuario
                FROM programacion_unidades p
                JOIN usuarios u ON u.id_usuario = :idUsuario
                WHERE p.codigo_viaje = :codigoViaje
                """, Map.of("codigoViaje", codigoViaje, "incidencia", incidencia, "idUsuario", idUsuario));
        return filasInsertadas > 0;
    }

    public void cargarIncidencias(List<Map<String, Object>> viajes, String columnaCodigoViaje,
                                  boolean incluirCantidad) {
        List<Integer> codigosViaje = viajes.stream()
                .map(viaje -> (Integer) viaje.get(columnaCodigoViaje))
                .toList();
        Map<Integer, List<String>> incidenciasPorViaje = new HashMap<>();

        for (List<Integer> lote : Lists.partition(codigosViaje, 1000)) {
            jdbcTemplate.query("""
                    SELECT codigo_viaje, incidencias
                    FROM historial_programacion
                    WHERE codigo_viaje IN (:codigosViaje)
                    ORDER BY codigo_viaje, fecha_hora, id_historial
                    """, Map.of("codigosViaje", lote), fila -> {
                incidenciasPorViaje.computeIfAbsent(fila.getInt("codigo_viaje"), id -> new ArrayList<>())
                        .add(fila.getString("incidencias"));
            });
        }

        for (Map<String, Object> viaje : viajes) {
            List<String> incidencias = incidenciasPorViaje.getOrDefault(viaje.get(columnaCodigoViaje), List.of());
            viaje.put("incidencia", String.join("\n", incidencias));
            if (incluirCantidad) {
                viaje.put("cantidadIncidencias", incidencias.size());
            }
        }
    }
}
