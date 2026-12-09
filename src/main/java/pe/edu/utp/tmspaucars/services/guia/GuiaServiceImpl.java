package pe.edu.utp.tmspaucars.services.guia;

import com.google.common.base.Preconditions;
import com.google.common.base.Throwables;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.tmspaucars.dao.GuiaRepository;
import pe.edu.utp.tmspaucars.dao.programacion.ProgramacionRepository;
import pe.edu.utp.tmspaucars.dtos.GuiaRequestDTO;
import pe.edu.utp.tmspaucars.dtos.GuiaResponseDTO;
import pe.edu.utp.tmspaucars.models.EstadoProgramacion;
import pe.edu.utp.tmspaucars.models.Guia;
import pe.edu.utp.tmspaucars.models.ProgramacionUnidad;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GuiaServiceImpl implements GuiaService {

    private final GuiaRepository guiaRepository;
    private final ProgramacionRepository programacionRepository;

    @Override
    @Transactional
    public List<GuiaResponseDTO> crearGuias(List<GuiaRequestDTO> solicitudes) {
        Preconditions.checkArgument(solicitudes != null && !solicitudes.isEmpty(),
                "Debe enviar una lista con al menos una guía.");

        List<Guia> guias = solicitudes.stream().map(this::prepararGuia).toList();
        verificarGuiasDuplicadas(guias);

        List<Guia> guardadas;
        try {
            guardadas = guiaRepository.saveAllAndFlush(guias);
        } catch (DataIntegrityViolationException e) {
            boolean identidadDuplicada = Throwables.getCausalChain(e).stream()
                    .filter(ConstraintViolationException.class::isInstance)
                    .map(ConstraintViolationException.class::cast)
                    .map(ConstraintViolationException::getConstraintName)
                    .filter(nombre -> nombre != null)
                    .anyMatch(nombre -> Guia.RESTRICCION_IDENTIDAD.equals(nombre)
                            || nombre.endsWith("." + Guia.RESTRICCION_IDENTIDAD));
            if (identidadDuplicada) {
                throw new GuiaDuplicadaException("Una de las guías ya está registrada.", e);
            }
            throw e;
        }

        guardadas.forEach(guia -> log.info("Guía {} asignada al viaje {}", guia.getIdGuia(), guia.getCodigoViaje()));
        return guardadas.stream().map(GuiaResponseDTO::from).toList();
    }

    private void verificarGuiasDuplicadas(List<Guia> guias) {
        Set<ClaveGuia> claves = new HashSet<>();
        for (Guia guia : guias) {
            String tipo = guia.getTipoGuia();
            String serie = guia.getSerie();
            String correlativa = guia.getCorrelativa();

            if (!claves.add(new ClaveGuia(tipo, serie, correlativa))) {
                throw new GuiaDuplicadaException(
                        "La guía de tipo %s, serie %s y correlativa %s está repetida en la lista."
                                .formatted(tipo, serie, correlativa));
            }
            if (guiaRepository.existsByTipoGuiaAndSerieAndCorrelativa(tipo, serie, correlativa)) {
                throw new GuiaDuplicadaException(
                        "La guía de tipo %s, serie %s y correlativa %s ya está registrada."
                                .formatted(tipo, serie, correlativa));
            }
        }
    }

    private record ClaveGuia(String tipo, String serie, String correlativa) {
    }

    private Guia prepararGuia(GuiaRequestDTO dto) {
        Preconditions.checkArgument(dto != null, "La lista no puede contener guías nulas.");
        Preconditions.checkArgument(dto.codigoViaje() != null, "Debe indicar el código de viaje.");
        Preconditions.checkArgument(dto.usuario() != null, "Debe indicar el usuario de la guía.");
        Preconditions.checkArgument("09".equals(dto.tipoGuia()) || "31".equals(dto.tipoGuia()),
                "El tipo de guía debe ser 09 o 31.");
        Preconditions.checkArgument(StringUtils.isNotBlank(dto.serie()), "Debe indicar la serie de la guía.");
        Preconditions.checkArgument(StringUtils.isNotBlank(dto.correlativa()),
                "Debe indicar la correlativa de la guía.");
        ProgramacionUnidad viaje = programacionRepository.findByCodigoViaje(dto.codigoViaje())
                .orElseThrow(() -> new IllegalArgumentException("No existe el viaje " + dto.codigoViaje() + "."));
        Preconditions.checkArgument(viaje.getEstadoProgramacion() == EstadoProgramacion.PROGRAMADO,
                "Solo se pueden registrar guías para viajes en estado PROGRAMADO.\nEl viaje %s está %s.",
                viaje.getCodigoViaje(), viaje.getEstadoProgramacion());

        return Guia.builder()
                .codigoViaje(dto.codigoViaje())
                .tipoGuia(dto.tipoGuia())
                .serie(dto.serie())
                .correlativa(dto.correlativa())
                .rutaImagen(dto.rutaImagen())
                .recibida(dto.recibida() != null ? dto.recibida() : "NO")
                .fechaRecibida(LocalDateTime.now()) // Se registra la hora actual
                .usuario(dto.usuario())
                .build();
    }

    @Override
    public List<GuiaResponseDTO> obtenerPorViaje(Integer codigoViaje) {
        return guiaRepository.findByCodigoViaje(codigoViaje).stream()
                .map(GuiaResponseDTO::from)
                .collect(Collectors.toList());
    }
}
