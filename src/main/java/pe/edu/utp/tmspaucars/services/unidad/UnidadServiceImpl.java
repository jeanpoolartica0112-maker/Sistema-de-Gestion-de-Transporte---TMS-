package pe.edu.utp.tmspaucars.services.unidad;

import com.google.common.base.Preconditions;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pe.edu.utp.tmspaucars.dao.UnidadRepository;
import pe.edu.utp.tmspaucars.dao.programacion.ProgramacionRepository;
import pe.edu.utp.tmspaucars.dtos.UnidadRequestDTO;
import pe.edu.utp.tmspaucars.dtos.UnidadResponseDTO;
import pe.edu.utp.tmspaucars.models.Unidad;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UnidadServiceImpl implements UnidadService {

    private final UnidadRepository unidadRepository;
    private final ProgramacionRepository programacionRepository;

    @Override
    public Unidad crearUnidad(UnidadRequestDTO dto) {
        Preconditions.checkArgument(dto.placa() != null && !dto.placa().isBlank(),
                "La placa es obligatoria");

        Preconditions.checkArgument(dto.capacidadCarga() != null && dto.capacidadCarga() > 0,
                "La capacidad de carga debe ser mayor a 0");

        Preconditions.checkArgument(dto.idUsuario() != null, "El idUsuario es obligatorio");

        Preconditions.checkArgument(dto.fechaSoat() != null && dto.fechaSoat().isAfter(LocalDate.now().minusDays(1)),
                "La fecha del SOAT no puede ser anterior a hoy");

        Preconditions.checkArgument(!unidadRepository.existsById(dto.placa()),
                "La unidad con placa %s ya está registrada", dto.placa());

        Unidad unidad = Unidad.builder()
                .placa(dto.placa())
                .tipo(dto.tipo())
                .capacidadCarga(dto.capacidadCarga())
                .configuracionVehicular(dto.configuracionVehicular())
                .certificadoVehicular(dto.certificadoVehicular())
                .fechaSoat(dto.fechaSoat())
                .fechaRevisionTecnica(dto.fechaRevisionTecnica())
                .idUsuario(dto.idUsuario())
                .build();

        return unidadRepository.save(unidad);
    }

    @Override
    public List<UnidadResponseDTO> listarTodas() {
        LocalDate hoy = LocalDate.now();
        return unidadRepository.findAll().stream()
            .map(unidad -> UnidadResponseDTO.from(unidad, hoy))
            .collect(Collectors.toList());
    }

    @Override
    public UnidadResponseDTO obtenerPorPlaca(String placa) {
        return unidadRepository.findById(placa)
                .map(UnidadResponseDTO::from)
                .orElseThrow(() -> new RuntimeException("Placa "+ placa + " no encontrada en la BD"));
    }

    @Override
    @Transactional
    public UnidadResponseDTO actualizar(String placa, UnidadRequestDTO dto) {
        Unidad unidad = unidadRepository.findById(placa)
                .orElseThrow(() -> new RuntimeException("Placa "+ placa + " no encontrada en la BD"));

        Preconditions.checkArgument(dto.capacidadCarga() != null && dto.capacidadCarga() > 0, "La capacidad de carga debe ser mayor a 0");

        unidad.setTipo(dto.tipo());
        unidad.setCapacidadCarga(dto.capacidadCarga());
        unidad.setConfiguracionVehicular(dto.configuracionVehicular());
        unidad.setCertificadoVehicular(dto.certificadoVehicular());
        unidad.setFechaSoat(dto.fechaSoat());
        unidad.setFechaRevisionTecnica(dto.fechaRevisionTecnica());
//        unidad.setFechaPermisoMtc(dto.fechaPermisoMtc());


        Unidad actualizada = unidadRepository.save(unidad);
        log.info("Unidad {} actualizada", placa);
        return UnidadResponseDTO.from(actualizada);
    }

    @Override
    @Transactional
    public void eliminar(String placa) {
        Unidad unidad = unidadRepository.findParaEliminarByPlaca(placa)
                .orElseThrow(() -> new NoSuchElementException("Unidad no encontrada con placa: " + placa));

        Preconditions.checkState(
                !programacionRepository.existsByTractoOrAcoplado(unidad.getPlaca(), unidad.getPlaca()),
                "No se puede eliminar la unidad %s porque está asignada a un viaje.", unidad.getPlaca()
        );

        unidadRepository.delete(unidad);
        unidadRepository.flush();
        log.info("Unidad {} eliminada", placa);
    }
}
