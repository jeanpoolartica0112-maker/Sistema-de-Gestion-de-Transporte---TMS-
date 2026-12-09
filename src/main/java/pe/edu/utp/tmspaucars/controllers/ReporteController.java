package pe.edu.utp.tmspaucars.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroReporteCobrosDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroReporteProgramacionDTO;
import pe.edu.utp.tmspaucars.services.reportes.ReporteService;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    //   Reportes programacion -----
    @GetMapping("/unidades-despachadas")
    public ResponseEntity<?> unidadesDespachadas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) String destino) {
        try {
            return ResponseEntity.ok(reporteService.unidadesDespachadas(fechaInicio, fechaFin, origen, destino));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/productividad")
    public ResponseEntity<?> productividad(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        try {
            return ResponseEntity.ok(reporteService.productividad(fechaInicio, fechaFin));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/viajes-por-estado")
    public ResponseEntity<?> viajesPorEstado(@ModelAttribute FiltroReporteProgramacionDTO filtro) {
        try {
            return ResponseEntity.ok(reporteService.viajesPorEstado(filtro));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }


    //  Reportes finanzas - Facturas ----------------
    @GetMapping("/facturas-pendientes")
    public ResponseEntity<?> facturasPendientes(@ModelAttribute FiltroFacturasPendientesDTO filtro) {
        try {
            return ResponseEntity.ok(reporteService.facturasPendientes(filtro));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/comportamiento-pago")
    public ResponseEntity<?> comportamientoPago(@ModelAttribute FiltroFacturasPendientesDTO filtro) {
        try {
            return ResponseEntity.ok(reporteService.comportamientoPago(filtro));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/cobros")
    public ResponseEntity<?> cobros(@ModelAttribute FiltroReporteCobrosDTO filtro) {
        try {
            return ResponseEntity.ok(reporteService.cobros(filtro));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("detail", e.getMessage()));
        }
    }

    @GetMapping("/resumen-financiero")
    public ResponseEntity<?> resumenFinanciero(
            @RequestParam(name = "fechaInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(name = "fechaFin", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
        try {
            return ResponseEntity.ok(reporteService.resumenFinanciero(fechaInicio, fechaFin));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("detail", e.getMessage()));
        }
    }


}
