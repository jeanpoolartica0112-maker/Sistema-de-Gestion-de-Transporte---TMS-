package pe.edu.utp.tmspaucars.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.tmspaucars.dtos.GuiaRequestDTO;
import pe.edu.utp.tmspaucars.dtos.GuiaResponseDTO;
import pe.edu.utp.tmspaucars.services.guia.GuiaDuplicadaException;
import pe.edu.utp.tmspaucars.services.guia.GuiaService;

import java.util.List;

@RestController
@RequestMapping("/api/guias")
@RequiredArgsConstructor
public class GuiaController {

    private final GuiaService guiaService;

    @PostMapping
    public ResponseEntity<?> crear(@RequestBody List<GuiaRequestDTO> guias) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(guiaService.crearGuias(guias));
        } catch (GuiaDuplicadaException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/viaje/{codigoViaje}")
    public ResponseEntity<List<GuiaResponseDTO>> listarPorViaje(@PathVariable Integer codigoViaje) {
        return ResponseEntity.ok(guiaService.obtenerPorViaje(codigoViaje));
    }
}
