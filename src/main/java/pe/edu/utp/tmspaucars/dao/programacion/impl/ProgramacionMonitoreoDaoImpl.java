package pe.edu.utp.tmspaucars.dao.programacion.impl;

import com.google.common.base.Preconditions;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.programacion.FiltrosProgramacionSql;
import pe.edu.utp.tmspaucars.dao.programacion.HistorialProgramacionDao;
import pe.edu.utp.tmspaucars.dao.programacion.ProgramacionMonitoreoDao;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroViajeDTO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ProgramacionMonitoreoDaoImpl implements ProgramacionMonitoreoDao {

    private final JdbcTemplate jdbcTemplate;
    private final HistorialProgramacionDao historialDao;

    @Override
    public Map<String, Object> listarMonitoreoPaginados(FiltroViajeDTO filtro) {
        int pagina = filtro.pagina() == null ? 0 : filtro.pagina();
        int limite = filtro.tamanioPagina() == null ? 100 : filtro.tamanioPagina();
        Preconditions.checkArgument(pagina >= 0, "La página no puede ser negativa.");
        Preconditions.checkArgument(limite > 0 && limite <= 100, "El tamaño de página debe estar entre 1 y 100.");

        StringBuilder sqlBase = new StringBuilder("""
            FROM programacion_unidades p
            left join guias g on g.codigo_viaje = p.codigo_viaje and g.tipo_guia = '31'
            inner JOIN clientes c ON p.ruc = c.ruc 
            inner JOIN conductores co ON p.id_conductor = co.id_conductor
            left join facturas_programacion fp on fp.codigo_viaje = p.codigo_viaje
            left join facturas ft on ft.id_factura = fp.id_factura
            where 1=1
            """);

        List<Object> parametros = FiltrosProgramacionSql.aplicar(sqlBase, filtro);

        // --- 2. Consulta para saber el TOTAL de registros (para la paginación) ---
        String sqlCount = "SELECT COUNT(DISTINCT p.codigo_viaje) " + sqlBase.toString();
        Integer totalRegistros = jdbcTemplate.queryForObject(sqlCount, Integer.class, parametros.toArray());

        // --- 3. Consulta para traer los datos de la página actual ---
        String sqlData = """
            SELECT 
                p.codigo_viaje,
                date_format(p.fecha_programacion, '%d-%m-%Y') as fecha_programacion,
                c.razon_social, 
                group_concat(distinct concat(g.serie, '-', correlativa) separator '\n') as guias,
                p.tracto, p.acoplado,
                concat(co.nombres, ' ', co.apellidos) as conductor, 
                p.origen, p.destino,
                p.estado_programacion,
                ANY_VALUE(g.recibida) AS recibida
            """ + sqlBase.toString() + """
            group by p.codigo_viaje
            order by p.codigo_viaje desc
            LIMIT ? OFFSET ?
            """;

        List<Object> parametrosData = new ArrayList<>(parametros);
        parametrosData.add(limite);
        parametrosData.add((long) pagina * limite);

        List<Map<String, Object>> datosPagina = jdbcTemplate.queryForList(sqlData, parametrosData.toArray());
        historialDao.cargarIncidencias(datosPagina, "codigo_viaje", true);

        // 6. Estructura de respuesta
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("totalRegistros", totalRegistros);
        respuesta.put("paginaActual", pagina);
        respuesta.put("totalPaginas", (int) Math.ceil((double) totalRegistros / limite));
        respuesta.put("datos", datosPagina);

        return respuesta;
    }
}
