package pe.edu.utp.tmspaucars.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.tmspaucars.dtos.GuiaRequestDTO;
import pe.edu.utp.tmspaucars.dtos.ProgramacionResponseDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.FiltroViajeDTO;
import pe.edu.utp.tmspaucars.dtos.programacion.IncidenciaRequestDTO;
import pe.edu.utp.tmspaucars.models.EstadoProgramacion;
import pe.edu.utp.tmspaucars.services.guia.GuiaDuplicadaException;
import pe.edu.utp.tmspaucars.services.guia.GuiaService;
import pe.edu.utp.tmspaucars.services.monitoreo.MonitoreoService;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/monitoreo")
@RequiredArgsConstructor
public class MonitoreoController {

    private final MonitoreoService monitoreoService;
    private final GuiaService guiaService;

    @PostMapping("/listar")
    public ResponseEntity<Map<String, Object>> listar(@RequestBody FiltroViajeDTO filtro) {
        try {
            return ResponseEntity.ok(monitoreoService.listarMonitoreoPaginados(filtro));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("detail", e.getMessage()));
        }
    }

    @PostMapping("/{id}/incidencias")
    public ResponseEntity<?> agregarIncidencia(@PathVariable Integer id,
                                              @Valid @RequestBody IncidenciaRequestDTO dto) {
        try {
            monitoreoService.agregarIncidencia(id, dto);
            return ResponseEntity.noContent().build();
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/guias")
    public ResponseEntity<?> agregarGuias(@RequestBody List<GuiaRequestDTO> guias) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(guiaService.crearGuias(guias));
        } catch (GuiaDuplicadaException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<?> cambiarEstado(@PathVariable Integer id, @RequestParam EstadoProgramacion nuevoEstado) {
        try {
            ProgramacionResponseDTO response = monitoreoService.cambiarEstado(id, nuevoEstado);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
