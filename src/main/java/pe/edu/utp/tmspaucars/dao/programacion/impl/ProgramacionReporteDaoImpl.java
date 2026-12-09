package pe.edu.utp.tmspaucars.dao.programacion.impl;

import com.google.common.base.Preconditions;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.stereotype.Repository;
import pe.edu.utp.tmspaucars.dao.programacion.FiltrosProgramacionSql;
import pe.edu.utp.tmspaucars.dao.programacion.ProgramacionReporteDao;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroViajeDTO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ProgramacionReporteDaoImpl implements ProgramacionReporteDao {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Map<String, Object> listarFletesPaginados(FiltroViajeDTO filtro) {
        int pagina = filtro.pagina() == null ? 0 : filtro.pagina();
        int limite = filtro.tamanioPagina() == null ? 100 : filtro.tamanioPagina();
        Preconditions.checkArgument(pagina >= 0, "La página no puede ser negativa.");
        Preconditions.checkArgument(limite > 0, "El tamaño de página debe ser mayor a cero.");

        // --- 1. Armamos la base de la consulta y los filtros ---
        StringBuilder sqlBase = new StringBuilder("""
            FROM programacion_unidades p 
            JOIN clientes c ON p.ruc = c.ruc  
            JOIN conductores co ON p.id_conductor = co.id_conductor
            LEFT JOIN facturas_programacion fp on fp.codigo_viaje = p.codigo_viaje
            left join facturas ft on ft.id_factura = fp.id_factura
            WHERE 1=1
            """);

        List<Object> parametros = FiltrosProgramacionSql.aplicar(sqlBase, filtro);

        // --- 2. Consulta para saber el TOTAL de registros (para la paginación) ---
        String sqlCount = "SELECT COUNT(*) " + sqlBase.toString();
        Integer totalRegistros = jdbcTemplate.queryForObject(sqlCount, Integer.class, parametros.toArray());

        // --- 3. Consulta para traer los datos de la página actual ---
        String sqlData = """
            SELECT 
                p.codigo_viaje, 
                DATE_FORMAT(p.fecha_programacion, '%d-%m-%Y') AS fecha_programacion, 
                c.razon_social, p.tracto, p.acoplado, p.ruc,
                concat(co.nombres, ' ', co.apellidos) AS nombre_conductor,
                co.id_conductor, 
                p.origen, p.destino, p.detalle, p.estado_programacion,
                p.monto_flete, fp.id_factura as facturado,
                ft.numero_factura
            """ + sqlBase + """
            ORDER BY p.codigo_viaje DESC
            LIMIT ? OFFSET ?
            """;

        // Copiamos los parámetros de los filtros y agregamos los de paginación
        List<Object> parametrosData = new ArrayList<>(parametros);
        parametrosData.add(limite);
        parametrosData.add((long) pagina * limite);

        List<Map<String, Object>> datosPagina = jdbcTemplate.queryForList(sqlData, parametrosData.toArray());

        // --- 4. Devolvemos todo en un solo JSON estructurado ---
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("totalRegistros", totalRegistros);
        respuesta.put("paginaActual", pagina);
        respuesta.put("totalPaginas", (int) Math.ceil((double) totalRegistros / limite));
        respuesta.put("datos", datosPagina);

        return respuesta;
    }
}
