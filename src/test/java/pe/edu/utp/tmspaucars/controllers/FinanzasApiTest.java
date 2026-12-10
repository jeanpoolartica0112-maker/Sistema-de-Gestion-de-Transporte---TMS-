package pe.edu.utp.tmspaucars.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.edu.utp.tmspaucars.dao.finanzas.CobroDao;
import pe.edu.utp.tmspaucars.dao.finanzas.FinanzasReporteDao;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.services.finanzas.FinanzasServiceImpl;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class FinanzasApiTest {
    @Mock
    private FinanzasReporteDao finanzasDao;

    @Mock
    private CobroDao cobroDao;

    private MockMvc mvc;

    @BeforeEach
    void configurarApi() {
        var servicio = new FinanzasServiceImpl(finanzasDao, null, null, null, cobroDao);
        mvc = MockMvcBuilders.standaloneSetup(new FinanzasController(servicio, null)).build();
    }

    @Test
    void devuelveLaListaDeFacturasSinPaginacion() throws Exception {
        var filtro = new FiltroFacturasPendientesDTO(null, null, null, null, null, null, null, null, null);
        List<Map<String, Object>> datos = List.of(Map.of(
                "id_factura", 7, "fecha_emision", "2026-12-01", "fecha_vcto", "2026-12-20"));
        when(finanzasDao.listarFinanzasPorFactura(filtro, null, null, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(datos));

        mvc.perform(get("/api/finanzas/"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Total-Registros"))
                .andExpect(jsonPath("$[0].id_factura").value(7))
                .andExpect(jsonPath("$[0].fecha_emision").value("2026-12-01"))
                .andExpect(jsonPath("$[0].fecha_vcto").value("2026-12-20"));
    }

    @Test
    void aplicaLosFiltrosYDevuelveLaPaginacionEnLosEncabezados() throws Exception {
        var filtro = new FiltroFacturasPendientesDTO(null, "F-", "Cliente AC", true, null, "parcial",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), FiltroFacturasPendientesDTO.TipoFecha.EMISION);
        var pagina = PageRequest.of(1, 1);
        List<Map<String, Object>> datos = List.of(Map.of("id_factura", 7, "estado_cobro", "PARCIAL"));
        when(finanzasDao.listarFinanzasPorFactura(filtro, "VENCIDA", "PARCIAL", pagina))
                .thenReturn(new PageImpl<>(datos, pagina, 3));

        mvc.perform(get("/api/finanzas")
                        .queryParam("filtro", "F-").queryParam("razonSocial", "Cliente AC")
                        .queryParam("soloVencidas", "true").queryParam("estadoCobro", "parcial")
                        .queryParam("tipoFecha", "EMISION")
                        .queryParam("fechaInicio", "2026-12-01").queryParam("fechaFin", "2026-12-31")
                        .queryParam("pagina", "1").queryParam("tamanioPagina", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Registros", "3"))
                .andExpect(header().string("X-Pagina-Actual", "1"))
                .andExpect(header().string("X-Total-Paginas", "3"))
                .andExpect(jsonPath("$[0].estado_cobro").value("PARCIAL"));
    }

    @Test
    void rechazaRangosEstadosYPaginacionInvalidosAntesDeConsultar() throws Exception {
        mvc.perform(get("/api/finanzas").queryParam("fechaInicio", "2026-12-31").queryParam("fechaFin", "2026-12-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/finanzas").queryParam("estadoCobro", "OTRO")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/finanzas").queryParam("pagina", "-1")).andExpect(status().isBadRequest());
        verifyNoInteractions(finanzasDao);
    }

    @Test
    void listaLosCobrosYDevuelveElDetalleDeLaOperacionSolicitada() throws Exception {
        Map<String, Object> cobro = Map.of("id_cobro", 11, "numero_operacion", "001234",
                "fecha_operacion", "2026-12-09", "cantidad_facturas", 2, "tipo_movimiento", "INGRESO",
                "monto_cobrado", 300, "monto_recibido", 288, "descuento_total", 15);
        when(cobroDao.listarCobros()).thenReturn(List.of(Map.of("id_cobro", 12, "cantidad_facturas", 0), cobro));
        when(cobroDao.obtenerResumen(11)).thenReturn(Optional.of(cobro));
        when(cobroDao.listarFacturasDelCobro(11)).thenReturn(List.of(
                Map.of("id_factura", 1, "numero_factura", "F-1", "estado_cobro", "PARCIAL"),
                Map.of("id_factura", 2, "numero_factura", "F-2", "estado_cobro", "COBRADO")));

        mvc.perform(get("/api/finanzas/cobros")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].cantidad_facturas").value(2));
        mvc.perform(get("/api/finanzas/cobros/11")).andExpect(status().isOk())
                .andExpect(jsonPath("$.numero_operacion").value("001234"))
                .andExpect(jsonPath("$.fecha_operacion").value("2026-12-09"))
                .andExpect(jsonPath("$.tipo_movimiento").value("INGRESO"))
                .andExpect(jsonPath("$.monto_cobrado").value(300))
                .andExpect(jsonPath("$.monto_recibido").value(288))
                .andExpect(jsonPath("$.descuento_total").value(15))
                .andExpect(jsonPath("$.facturas[0].estado_cobro").value("PARCIAL"))
                .andExpect(jsonPath("$.facturas[1].numero_factura").value("F-2"));
    }

    @Test
    void responde404ParaUnCobroInexistenteY422ParaUnIdInvalido() throws Exception {
        when(cobroDao.obtenerResumen(99)).thenReturn(Optional.empty());
        mvc.perform(get("/api/finanzas/cobros/99")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("El cobro no existe."));
        mvc.perform(get("/api/finanzas/cobros/0")).andExpect(status().isUnprocessableContent());
    }
}
