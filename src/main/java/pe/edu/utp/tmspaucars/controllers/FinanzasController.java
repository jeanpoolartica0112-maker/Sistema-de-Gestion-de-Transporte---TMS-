package pe.edu.utp.tmspaucars.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.utp.tmspaucars.dtos.CobroCreadoDTO;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;
import pe.edu.utp.tmspaucars.dtos.FacturaRequestDTO;
import pe.edu.utp.tmspaucars.dtos.FiltroFacturasPendientesDTO;
import pe.edu.utp.tmspaucars.services.facturas.FacturaService;
import pe.edu.utp.tmspaucars.services.finanzas.FinanzasService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finanzas")
@RequiredArgsConstructor
public class FinanzasController {

    private final FinanzasService finanzasService;
    private final FacturaService facturaService;

    @GetMapping({"", "/"})
    public ResponseEntity<List<Map<String, Object>>> listarFinanzasPorFactura(
            @ModelAttribute FiltroFacturasPendientesDTO filtro,
            @RequestParam(name = "pagina", required = false) Integer pagina,
            @RequestParam(name = "tamanioPagina", required = false) Integer tamanioPagina) {
        var resultado = finanzasService.listarFinanzasPorFactura(filtro, pagina, tamanioPagina);
        var respuesta = ResponseEntity.ok();
        if (resultado.getPageable().isPaged()) {
            respuesta.header("X-Total-Registros", Long.toString(resultado.getTotalElements()))
                    .header("X-Pagina-Actual", Integer.toString(resultado.getNumber()))
                    .header("X-Total-Paginas", Integer.toString(resultado.getTotalPages()));
        }
        return respuesta.body(resultado.getContent());
    }

    @GetMapping("/lista-general")
    public ResponseEntity<List<Map<String, Object>>> listarFinanzasListaGeneral() {
        List<Map<String, Object>> resultado = finanzasService.listarFinanzasListaGeneral();
        return ResponseEntity.ok(resultado);
    }

    @GetMapping("/facturas-pendientes/{ruc}")
    public List<Map<String, Object>> listarFacturasPendientes(@PathVariable String ruc) {
        validarRuc(ruc);
        return finanzasService.listarFacturasPendientes(ruc);
    }

    @GetMapping("/bancos")
    public List<Map<String, Object>> listarBancosActivos() {
        return finanzasService.listarBancosActivos();
    }

    @GetMapping("/cobros")
    public List<Map<String, Object>> listarCobros() {
        return finanzasService.listarCobros();
    }

    @PostMapping("/cobros")
    public ResponseEntity<CobroCreadoDTO> registrarCobro(@Valid @RequestBody CobroRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(finanzasService.registrarCobro(datos));
    }

    @GetMapping("/cobros/{idCobro}")
    public Map<String, Object> obtenerCobro(@PathVariable Integer idCobro) {
        if (idCobro <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El id del cobro debe ser positivo.");
        }
        return finanzasService.obtenerCobro(idCobro);
    }

    @PostMapping("/facturas")
    public ResponseEntity<Map<String, Object>> registrarFactura(@Valid @RequestBody FacturaRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facturaService.registrarFactura(datos));
    }

    @GetMapping("/facturas")
    public List<Map<String, Object>> listarFacturas() {
        return facturaService.listarFacturas();
    }

    @GetMapping("/facturas/{idFactura}")
    public Map<String, Object> obtenerFactura(@PathVariable Integer idFactura) {
        if (idFactura <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El id de la factura debe ser positivo.");
        }
        return facturaService.obtenerFactura(idFactura);
    }

    @GetMapping("/viajes-pendientes")
    public Map<String, Object> listarViajesPendientes(@RequestParam String ruc) {
        validarRuc(ruc);
        return facturaService.listarViajesPendientes(ruc);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> errorDeFinanzas(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("detail", e.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> datosInvalidos(MethodArgumentNotValidException e) {
        String mensaje = e.getBindingResult().getFieldErrors().stream()
                .findFirst().map(error -> error.getField() + " " + error.getDefaultMessage())
                .orElse("Los datos de la solicitud son inválidos.");
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(Map.of("detail", mensaje));
    }

    private void validarRuc(String ruc) {
        if (!ruc.matches("[0-9]{11}")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El RUC debe tener 11 dígitos.");
        }
    }
}
