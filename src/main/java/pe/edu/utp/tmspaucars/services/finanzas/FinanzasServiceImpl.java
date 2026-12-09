package pe.edu.utp.tmspaucars.services.finanzas;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.utp.tmspaucars.dao.UsuarioRepository;
import pe.edu.utp.tmspaucars.dao.facturas.FacturaRepository;
import pe.edu.utp.tmspaucars.dao.finanzas.CobroDao;
import pe.edu.utp.tmspaucars.dao.finanzas.FinanzasReporteDao;
import pe.edu.utp.tmspaucars.dao.finanzas.FinanzasRepository;
import pe.edu.utp.tmspaucars.dtos.CobroCreadoDTO;
import pe.edu.utp.tmspaucars.dtos.CobroRequestDTO;
import pe.edu.utp.tmspaucars.models.Factura;
import pe.edu.utp.tmspaucars.models.Finanzas;
import pe.edu.utp.tmspaucars.models.ResumenCobro;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FinanzasServiceImpl implements FinanzasService {

    private final FinanzasReporteDao finanzasReporteDao;
    private final FinanzasRepository finanzasRepository;
    private final FacturaRepository facturaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CobroDao cobroDao;

    @Override
    public List<Map<String, Object>> listarFinanzasListaGeneral() {
        return finanzasReporteDao.listarFinanzasListaGeneral();
    }

    @Override
    public List<Map<String, Object>> listarFinanzasPorFactura() {
        return finanzasReporteDao.listarFinanzasPorFactura();
    }

    @Override
    public List<Map<String, Object>> listarFacturasPendientes(String ruc) {
        return finanzasReporteDao.listarFacturasPendientes(ruc);
    }

    @Override
    public List<Map<String, Object>> listarBancosActivos() {
        return cobroDao.listarBancosActivos();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CobroCreadoDTO registrarCobro(CobroRequestDTO datos) {
        Map<Integer, BigDecimal> netos = calcularNetos(datos);
        Map<Integer, Factura> facturas = bloquearFacturas(netos.keySet(), datos.ruc());

        if (usuarioRepository.findByIdUsuario(datos.idUsuario()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe.");
        }
        if (datos.idBanco() != null && !cobroDao.existeBancoActivo(datos.idBanco())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El banco no existe o está inactivo.");
        }
        Map<Integer, ResumenCobro> resumenes = calcularResumenes(datos.facturas(), facturas);

        Integer idCobro = cobroDao.insertarCobro(datos);
        List<Finanzas> abonos = datos.facturas().stream()
                .map(aplicacion -> Finanzas.builder()
                        .idCobro(idCobro)
                        .idFactura(aplicacion.idFactura())
                        .fechaAbono(datos.fechaOperacion())
                        .montoCobrado(aplicacion.montoCobrado())
                        .montoDetraccion(aplicacion.montoDetraccion())
                        .ajuste(aplicacion.ajuste())
                        .conceptoAjuste(aplicacion.conceptoAjuste())
                        .estadoCobro(resumenes.get(aplicacion.idFactura()).estadoCobro())
                        .idUsuario(datos.idUsuario())
                        .build())
                .toList();
        List<CobroCreadoDTO.Abono> respuesta = finanzasRepository.saveAllAndFlush(abonos).stream()
                .map(abono -> {
                    ResumenCobro resumen = resumenes.get(abono.getIdFactura());
                    return new CobroCreadoDTO.Abono(abono.getIdFinanzas(), abono.getIdFactura(),
                            abono.getMontoCobrado(), abono.getMontoDetraccion(), abono.getAjuste(),
                            netos.get(abono.getIdFactura()), resumen.totalCobrado(), resumen.saldoPendiente(),
                            resumen.estadoCobro());
                })
                .toList();
        return new CobroCreadoDTO(idCobro, datos.montoRecibido(), respuesta, "Cobro registrado.");
    }

    private Map<Integer, BigDecimal> calcularNetos(CobroRequestDTO datos) {
        if ("BANCO".equals(datos.medioPago()) && datos.idBanco() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Selecciona el banco de la operación.");
        }
        if ("EFECTIVO".equals(datos.medioPago()) && datos.idBanco() != null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Un cobro en efectivo no debe tener banco.");
        }

        Map<Integer, BigDecimal> netos = new HashMap<>();
        for (CobroRequestDTO.Aplicacion aplicacion : datos.facturas()) {
            Integer idFactura = aplicacion.idFactura();
            if (aplicacion.montoDetraccion().compareTo(aplicacion.montoCobrado()) > 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "La detracción de la factura " + idFactura + " supera el monto aplicado.");
            }
            BigDecimal neto = aplicacion.montoCobrado().subtract(aplicacion.montoDetraccion()).add(aplicacion.ajuste());
            if (neto.signum() < 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "El neto de la factura " + idFactura + " es negativo.");
            }
            if (netos.putIfAbsent(idFactura, neto) != null) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "La factura " + idFactura + " está repetida.");
            }
        }
        BigDecimal total = netos.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (datos.montoRecibido().compareTo(total) != 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "El monto recibido (" + datos.montoRecibido() + ") debe coincidir con la suma neta aplicada (" + total + ").");
        }
        return netos;
    }

    private Map<Integer, Factura> bloquearFacturas(Set<Integer> ids, String ruc) {
        Map<Integer, Factura> facturas = new HashMap<>();
        for (Integer idFactura : ids.stream().sorted().toList()) {
            Factura factura = facturaRepository.findByIdFactura(idFactura)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La factura " + idFactura + " no existe."));
            if (!factura.getRuc().equals(ruc)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La factura " + idFactura + " pertenece a otro cliente.");
            }
            facturas.put(idFactura, factura);
        }
        return facturas;
    }

    private Map<Integer, ResumenCobro> calcularResumenes(List<CobroRequestDTO.Aplicacion> aplicaciones,
                                                         Map<Integer, Factura> facturas) {
        Map<Integer, ResumenCobro> resumenes = new HashMap<>();
        for (CobroRequestDTO.Aplicacion aplicacion : aplicaciones) {
            Integer idFactura = aplicacion.idFactura();
            BigDecimal montoTotal = facturas.get(idFactura).getMontoTotal();
            BigDecimal totalAnterior = finanzasRepository.totalCobrado(idFactura);
            BigDecimal saldoAnterior = montoTotal.subtract(totalAnterior);
            if (aplicacion.montoCobrado().compareTo(saldoAnterior) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "El abono de la factura " + idFactura + " supera el saldo pendiente de " + saldoAnterior + ".");
            }
            resumenes.put(idFactura, ResumenCobro.calcular(montoTotal, totalAnterior.add(aplicacion.montoCobrado())));
        }
        return resumenes;
    }
}
