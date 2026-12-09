package pe.edu.utp.tmspaucars.services.facturas;

import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.utp.tmspaucars.dao.UsuarioRepository;
import pe.edu.utp.tmspaucars.dao.clientes.ClienteRepository;
import pe.edu.utp.tmspaucars.dao.facturas.FacturaReporteDao;
import pe.edu.utp.tmspaucars.dao.facturas.FacturaRepository;
import pe.edu.utp.tmspaucars.dao.facturasprogramacion.FacturaProgramacionRepository;
import pe.edu.utp.tmspaucars.dao.finanzas.FinanzasReporteDao;
import pe.edu.utp.tmspaucars.dao.programacion.ProgramacionRepository;
import pe.edu.utp.tmspaucars.dtos.FacturaRequestDTO;
import pe.edu.utp.tmspaucars.models.Cliente;
import pe.edu.utp.tmspaucars.models.Factura;
import pe.edu.utp.tmspaucars.models.FacturasProgramacion;
import pe.edu.utp.tmspaucars.models.ProgramacionUnidad;
import pe.edu.utp.tmspaucars.models.ResumenCobro;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FacturaServiceImpl implements FacturaService {

    private final FacturaRepository facturaRepository;
    private final FacturaReporteDao facturaReporteDao;
    private final FacturaProgramacionRepository facturaProgramacionRepository;
    private final FinanzasReporteDao finanzasReporteDao;
    private final ProgramacionRepository programacionRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    public List<Factura> listarTodas() {
        return facturaRepository.findAll();
    }

    @Override
    public Factura guardar(Factura factura) {
        return facturaRepository.save(factura);
    }

    @Override
    public List<Map<String, Object>> listarFacturasListaGeneral() {
        return facturaReporteDao.listarFacturasListaGeneral();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> registrarFactura(FacturaRequestDTO datos) {
        List<Integer> codigos = datos.viajes().stream().map(FacturaRequestDTO.Viaje::codigoViaje).toList();
        if (codigos.stream().distinct().count() != codigos.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hay viajes repetidos en la factura.");
        }
        BigDecimal suma = datos.viajes().stream()
                .map(FacturaRequestDTO.Viaje::importe)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (suma.compareTo(datos.montoTotal()) != 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "La suma de los importes por viaje debe coincidir con el monto total.");
        }

        validarViajes(datos.ruc(), codigos);
        if (facturaRepository.existsByNumeroFactura(datos.numeroFactura())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El número de factura ya existe.");
        }
        if (!usuarioRepository.existsById(datos.idUsuario())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe.");
        }

        Factura factura = new Factura(null, datos.fechaEmision(), datos.fechaVcto(), datos.numeroFactura(),
                datos.ruc(), datos.montoTotal(), datos.detraccion().toBigIntegerExact().toString(),
                datos.idUsuario(), LocalDateTime.now());
        Integer idFactura;
        try {
            idFactura = facturaRepository.saveAndFlush(factura).getIdFactura();
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violacion
                    && violacion.getConstraintName() != null
                    && (violacion.getConstraintName().equalsIgnoreCase("numero_factura_UNIQUE")
                        || violacion.getConstraintName().endsWith(".numero_factura_UNIQUE"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El número de factura ya existe.", e);
            }
            throw e;
        }

        facturaProgramacionRepository.saveAll(datos.viajes().stream()
                .map(viaje -> new FacturasProgramacion(idFactura, viaje.codigoViaje(), viaje.importe()))
                .toList());
        return Map.of("id_factura", idFactura, "numero_factura", datos.numeroFactura(),
                "viajes", datos.viajes(), "message", "Factura registrada correctamente");
    }

    private void validarViajes(String ruc, List<Integer> codigos) {
        List<ProgramacionUnidad> viajes = programacionRepository.bloquearViajesParaFacturar(codigos);
        if (viajes.size() != codigos.size()) {
            Set<Integer> encontrados = viajes.stream().map(ProgramacionUnidad::getCodigoViaje).collect(Collectors.toSet());
            List<Integer> faltantes = codigos.stream().filter(codigo -> !encontrados.contains(codigo)).toList();
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Viajes no encontrados: " + faltantes);
        }
        List<Integer> deOtroCliente = viajes.stream()
                .filter(viaje -> !ruc.equals(viaje.getRuc()))
                .map(ProgramacionUnidad::getCodigoViaje)
                .toList();
        if (!deOtroCliente.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Viajes de otro cliente: " + deOtroCliente);
        }
        List<Integer> facturados = facturaProgramacionRepository.findByCodigoViajeIn(codigos).stream()
                .map(FacturasProgramacion::getCodigoViaje).distinct().sorted().toList();
        if (!facturados.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Viajes ya facturados: " + facturados);
        }
    }

    @Override
    public List<Map<String, Object>> listarFacturas() {
        return facturaReporteDao.listarFacturas();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> obtenerFactura(Integer idFactura) {
        Map<String, Object> respuesta = new LinkedHashMap<>(facturaReporteDao.obtenerFactura(idFactura)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La factura no existe.")));
        List<Map<String, Object>> abonos = finanzasReporteDao.listarAbonos(idFactura);
        BigDecimal totalCobrado = abonos.stream()
                .filter(abono -> "PARCIAL".equals(abono.get("estado_cobro")) || "COBRADO".equals(abono.get("estado_cobro")))
                .map(abono -> (BigDecimal) abono.get("monto_cobrado"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        ResumenCobro resumen = ResumenCobro.calcular((BigDecimal) respuesta.get("monto_total"), totalCobrado);
        respuesta.put("total_cobrado", resumen.totalCobrado());
        respuesta.put("saldo_pendiente", resumen.saldoPendiente());
        respuesta.put("estado_cobro", resumen.estadoCobro());
        respuesta.put("viajes", facturaReporteDao.obtenerViajesFactura(idFactura));
        respuesta.put("abonos", abonos);
        return respuesta;
    }

    @Override
    public Map<String, Object> listarViajesPendientes(String ruc) {
        Cliente cliente = clienteRepository.findById(ruc)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El RUC no existe."));
        return Map.of("viajes", facturaReporteDao.listarViajesPendientes(ruc),
                "valor_ruc", Map.of("ruc", cliente.getRuc(), "razon_social", cliente.getRazonSocial(),
                        "direccion", cliente.getDireccion(), "dias_credito", cliente.getDiasCredito()));
    }
}
