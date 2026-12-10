package pe.edu.utp.tmspaucars.controllers;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.edu.utp.tmspaucars.dao.finanzas.CobroDao;
import pe.edu.utp.tmspaucars.dao.reportes.ReporteDao;
import pe.edu.utp.tmspaucars.dao.reportes.impl.ReporteDaoImpl;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroReporteCobrosDTO;
import pe.edu.utp.tmspaucars.services.reportes.ExcelReporteService;
import pe.edu.utp.tmspaucars.services.reportes.ReporteServiceImpl;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.sql.SQLSyntaxErrorException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReportesFinanzasApiTest {
    private static final String COBROS = "/api/reportes/cobros";
    private static final String RESUMEN = "/api/reportes/resumen-financiero";
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 31);

    @Mock
    private ReporteDao reporteDao;

    @Mock
    private CobroDao cobroDao;

    @Mock
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    @BeforeEach
    void configurarReportes() {
        mvc = apiReportes(reporteDao);
    }

    @Test
    void filtraFacturasPendientesYDevuelveLasFechasComoCadenasIso() throws Exception {
        var filtro = new FiltroFacturasPendientesDTO(null, null, "Cliente AC", null, null, "cobrada",
                INICIO, FIN, FiltroFacturasPendientesDTO.TipoFecha.EMISION);
        when(reporteDao.facturasPorCobrar(filtro, null, "COBRADO")).thenReturn(List.of(Map.of(
                "id_factura", 7, "fecha_emision", INICIO, "fecha_vcto", FIN, "estado_cobro", "COBRADO", "saldo", 0)));

        mvc.perform(get("/api/reportes/facturas-pendientes").queryParam("razonSocial", "Cliente AC")
                        .queryParam("estadoCobro", "cobrada").queryParam("tipoFecha", "EMISION")
                        .queryParam("fechaInicio", INICIO.toString()).queryParam("fechaFin", FIN.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].fecha_emision").value("2026-12-01"))
                .andExpect(jsonPath("$.datos[0].fecha_vcto").value("2026-12-31"))
                .andExpect(jsonPath("$.datos[0].estado_cobro").value("COBRADO"));
    }

    @Test
    void calculaLaPuntualidadConElPagoCompletoYExcluyePendientesVigentes() throws Exception {
        var filtro = new FiltroFacturasPendientesDTO(null, null, null, null, null, null, null, null, null);
        LocalDate vence = LocalDate.of(2026, 12, 15);
        when(reporteDao.facturasComportamientoPago(filtro, null, null)).thenReturn(List.of(
                factura("A", vence, vence.minusDays(5), "VENCIDA"),
                factura("A", vence, vence, "VENCIDA"),
                factura("A", vence, vence.plusDays(1), "VENCIDA"),
                factura("A", vence, null, "VENCIDA"),
                factura("A", FIN, null, "VIGENTE"),
                factura("B", FIN, null, "VIGENTE"),
                factura("C", vence, vence.minusDays(1), "VENCIDA"),
                factura("D", vence, null, "VENCIDA")));

        mvc.perform(get("/api/reportes/comportamiento-pago"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClientes").value(4))
                .andExpect(jsonPath("$.datos[0].facturas_evaluadas").value(4))
                .andExpect(jsonPath("$.datos[0].pagadas_a_tiempo").value(2))
                .andExpect(jsonPath("$.datos[0].vencidas_pendientes").value(1))
                .andExpect(jsonPath("$.datos[0].porcentaje_puntualidad").value(50.0))
                .andExpect(jsonPath("$.datos[0].nivel_pago").value("IRREGULAR"))
                .andExpect(jsonPath("$.datos[1].nivel_pago").value("SIN_DATOS_EVALUABLES"))
                .andExpect(jsonPath("$.datos[2].nivel_pago").value("PUNTUAL"))
                .andExpect(jsonPath("$.datos[3].nivel_pago").value("IMPUNTUAL"))
                .andExpect(jsonPath("$.facturas[2].fecha_pago_total").value("2026-12-16"))
                .andExpect(jsonPath("$.facturas[2].puntualidad").value("PAGADA_TARDE"));
    }

    @Test
    void agrupaLosAbonosPorCobroYLosVinculaEnElExcel() throws Exception {
        var filtro = new FiltroReporteCobrosDTO(null, "20123456789", "Cliente AC", INICIO, FIN);
        when(cobroDao.listarCobros(filtro)).thenReturn(List.of(Map.of("id_cobro", 12), Map.of("id_cobro", 11)));
        Map<String, Object> abono = new LinkedHashMap<>();
        abono.put("id_cobro", 11);
        abono.put("numero_factura", "F-1");
        abono.put("estado_cobro", "PARCIAL");
        when(cobroDao.listarFacturasDelCobro(filtro)).thenReturn(List.of(abono));
        String parametros = "?ruc=20123456789&razonSocial=Cliente%20AC&fechaInicio=2026-12-01&fechaFin=2026-12-31";

        mvc.perform(get(URI.create(COBROS + parametros)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCobros").value(2))
                .andExpect(jsonPath("$.datos[0].facturas").isEmpty())
                .andExpect(jsonPath("$.datos[1].facturas[0].numero_factura").value("F-1"));

        byte[] contenido = mvc.perform(get(URI.create("/api/reportes/excel/cobros" + parametros)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
            var cobros = libro.getSheet("Cobros");
            var facturas = libro.getSheet("Facturas");
            assertEquals(2, cobros.getLastRowNum());
            assertEquals(1, facturas.getLastRowNum());
            assertEquals("Id Cobro", facturas.getRow(0).getCell(0).getStringCellValue());
            assertEquals(11.0, facturas.getRow(1).getCell(0).getNumericCellValue());
        }
    }

    @Test
    void informaQueFaltanEgresosEnJsonYExcelSiMySqlNoTieneLaTabla() throws Exception {
        when(jdbc.queryForList(contains("FROM finanzas fi"), any(Object[].class)))
                .thenReturn(List.of(Map.of("periodo", "2026-12", "total", 200)));
        when(jdbc.queryForList(contains("FROM egresos e"), any(Object[].class)))
                .thenThrow(errorMySql("42S02", 1146));
        MockMvc api = apiReportes(new ReporteDaoImpl(jdbc));
        String rango = "?fechaInicio=2026-12-01&fechaFin=2026-12-31";
        api.perform(get(RESUMEN + rango))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIngresos").value(200))
                .andExpect(jsonPath("$.egresosDisponibles").value(false))
                .andExpect(jsonPath("$.totalEgresos").value(nullValue()))
                .andExpect(jsonPath("$.detallePorMes[0].balance").value(nullValue()));

        byte[] contenido = api.perform(get("/api/reportes/excel/resumen-financiero" + rango))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
            var resumen = libro.getSheet("Resumen").getRow(1);
            assertEquals(CellType.BLANK, resumen.getCell(3).getCellType());
            assertEquals(CellType.BLANK, resumen.getCell(4).getCellType());
            assertFalse(resumen.getCell(5).getBooleanCellValue());
        }
    }

    @Test
    void calculaElBalanceCuandoLaFuenteDeEgresosEstaDisponible() throws Exception {
        when(reporteDao.ingresosPorMes(INICIO, FIN)).thenReturn(List.of(Map.of("periodo", "2026-12", "total", 200)));
        when(reporteDao.egresosPorMes(INICIO, FIN))
                .thenReturn(Optional.of(List.of(Map.of("periodo", "2026-12", "total", 50))));

        mvc.perform(get(RESUMEN).queryParam("fechaInicio", INICIO.toString()).queryParam("fechaFin", FIN.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.egresosDisponibles").value(true))
                .andExpect(jsonPath("$.totalEgresos").value(50))
                .andExpect(jsonPath("$.balance").value(150))
                .andExpect(jsonPath("$.detallePorMes[0].balance").value(150));
    }

    @Test
    void noOcultaOtrosErroresSqlEnLaConsultaDeEgresos() {
        when(jdbc.queryForList(contains("FROM egresos e"), any(Object[].class)))
                .thenThrow(errorMySql("42S22", 1054));
        var dao = new ReporteDaoImpl(jdbc);
        var error = assertThrows(BadSqlGrammarException.class, () -> dao.egresosPorMes(INICIO, FIN));
        assertEquals(1054, error.getSQLException().getErrorCode());
    }

    @Test
    void validaLosParametrosDeReportes() throws Exception {
        mvc.perform(get(RESUMEN)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Debe indicar fechaInicio en formato YYYY-MM-DD."));
        mvc.perform(get(COBROS).queryParam("idCobro", "0")).andExpect(status().isBadRequest());
        mvc.perform(get(COBROS).queryParam("fechaInicio", FIN.toString()).queryParam("fechaFin", INICIO.toString()))
                .andExpect(status().isBadRequest());
    }

    private MockMvc apiReportes(ReporteDao dao) {
        var servicio = new ReporteServiceImpl(dao, cobroDao);
        return MockMvcBuilders.standaloneSetup(new ReporteController(servicio),
                new ReporteExcelController(servicio, new ExcelReporteService())).build();
    }

    private static Map<String, Object> factura(String ruc, LocalDate vence, LocalDate pago, String situacion) {
        Map<String, Object> factura = new LinkedHashMap<>();
        factura.put("ruc", ruc);
        factura.put("razon_social", ruc);
        factura.put("fecha_vcto", vence);
        factura.put("fecha_pago_total", pago);
        factura.put("situacion", situacion);
        return factura;
    }

    private static BadSqlGrammarException errorMySql(String sqlState, int codigo) {
        return new BadSqlGrammarException("Prueba de egresos", "SELECT FROM egresos",
                new SQLSyntaxErrorException("Error simulado de MySQL", sqlState, codigo));
    }
}
