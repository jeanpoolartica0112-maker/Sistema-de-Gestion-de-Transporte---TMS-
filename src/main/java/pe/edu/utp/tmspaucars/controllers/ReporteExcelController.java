package pe.edu.utp.tmspaucars.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.tmspaucars.services.reportes.ExcelReporteService;
import pe.edu.utp.tmspaucars.services.reportes.ReporteService;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reportes/excel")
@RequiredArgsConstructor
public class ReporteExcelController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReporteService reporteService;
    private final ExcelReporteService excelService;

    // GET /api/reportes/excel/unidades-despachadas?fechaInicio=...&fechaFin=...&origen=Lima&destino=Pucallpa
    @GetMapping("/unidades-despachadas")
    public ResponseEntity<?> unidadesDespachadas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) String destino) {
        try {
            Map<String, Object> r = reporteService.unidadesDespachadas(fechaInicio, fechaFin, origen, destino);
            LinkedHashMap<String, List<Map<String, Object>>> hojas = new LinkedHashMap<>();
            hojas.put("Resumen", List.of(fila(r, "fechaInicio", "fechaFin", "totalViajes", "totalMontoFlete")));
            hojas.put("Por ruta", lista(r.get("porRuta")));
            hojas.put("Por ruta y unidad", lista(r.get("porRutaYUnidad")));
            return xlsx("unidades-despachadas", hojas);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/viajes-por-estado")
    public ResponseEntity<?> viajesPorEstado(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        try {
            Map<String, Object> r = reporteService.viajesPorEstado(estado, fechaInicio, fechaFin);
            LinkedHashMap<String, List<Map<String, Object>>> hojas = new LinkedHashMap<>();
            hojas.put("Resumen por estado", lista(r.get("resumen")));
            hojas.put("Viajes", lista(r.get("viajes")));
            return xlsx("viajes-por-estado", hojas);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/facturas-pendientes")
    public ResponseEntity<?> facturasPendientes(
            @RequestParam(defaultValue = "COBRAR") String tipo,
            @RequestParam(required = false) String filtro,
            @RequestParam(defaultValue = "false") boolean soloVencidas) {
        try {
            Map<String, Object> r = reporteService.facturasPendientes(tipo, filtro, soloVencidas);
            LinkedHashMap<String, List<Map<String, Object>>> hojas = new LinkedHashMap<>();
            hojas.put("Resumen", List.of(fila(r, "tipo", "totalDocumentos", "totalSaldo", "totalVencido")));
            hojas.put("Facturas pendientes", lista(r.get("datos")));
            return xlsx("facturas-pendientes-" + r.get("tipo").toString().toLowerCase(), hojas);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/resumen-financiero")
    public ResponseEntity<?> resumenFinanciero(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        try {
            Map<String, Object> r = reporteService.resumenFinanciero(fechaInicio, fechaFin);
            LinkedHashMap<String, List<Map<String, Object>>> hojas = new LinkedHashMap<>();
            hojas.put("Resumen", List.of(fila(r, "fechaInicio", "fechaFin", "totalIngresos", "totalEgresos", "balance")));
            hojas.put("Detalle por mes", lista(r.get("detallePorMes")));
            return xlsx("resumen-financiero", hojas);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/productividad")
    public ResponseEntity<?> productividad(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        try {
            Map<String, Object> r = reporteService.productividad(fechaInicio, fechaFin);
            LinkedHashMap<String, List<Map<String, Object>>> hojas = new LinkedHashMap<>();
            hojas.put("Por unidad", lista(r.get("porUnidad")));
            hojas.put("Por conductor", lista(r.get("porConductor")));
            return xlsx("productividad", hojas);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    private ResponseEntity<byte[]> xlsx(String nombreBase, LinkedHashMap<String, List<Map<String, Object>>> hojas) {
        byte[] contenido = excelService.generar(hojas);
        String archivo = nombreBase + "_" + LocalDate.now() + ".xlsx";
        ContentDisposition cd = ContentDisposition.attachment().filename(archivo).build();
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .body(contenido);
    }

    private Map<String, Object> fila(Map<String, Object> origen, String... claves) {
        Map<String, Object> fila = new LinkedHashMap<>();
        for (String clave : claves) {
            fila.put(clave, origen.get(clave));
        }
        return fila;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> lista(Object o) {
        return (List<Map<String, Object>>) o;
    }
}
