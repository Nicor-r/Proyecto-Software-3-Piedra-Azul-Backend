package com.piedrazul.api.citas.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.piedrazul.api.citas.domain.Cita;
import com.piedrazul.api.citas.domain.EstadoCita;
import com.piedrazul.api.citas.dto.AgendarCitaRequest;
import com.piedrazul.api.citas.dto.CitaDTO;
import com.piedrazul.api.citas.dto.FranjaDTO;
import com.piedrazul.api.citas.exception.FranjaNoDisponibleException;
import com.piedrazul.api.citas.exception.ReglaAgendamientoException;
import com.piedrazul.api.citas.infrastructure.repository.CitaRepository;
import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.domain.User;
import com.piedrazul.api.iam.infrastructure.entity.TerapistaJpaEntity;
import com.piedrazul.api.iam.infrastructure.repository.SpringDataTerapistaRepository;
import com.piedrazul.api.iam.repository.UserRepository;
import com.piedrazul.api.scheduling.domain.ConfiguracionAgenda;
import com.piedrazul.api.scheduling.domain.DiasAtencion;
import com.piedrazul.api.scheduling.domain.Doctor;
import com.piedrazul.api.scheduling.domain.FranjaHoraria;
import com.piedrazul.api.scheduling.domain.IntervaloCitas;
import com.piedrazul.api.scheduling.domain.VentanaAgendamiento;
import com.piedrazul.api.scheduling.repository.ConfiguracionAgendaRepository;
import com.piedrazul.api.scheduling.repository.DoctorRepository;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private ConfiguracionAgendaRepository configuracionAgendaRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SpringDataTerapistaRepository terapistaRepository;
    
    @Mock
    private com.piedrazul.api.scheduling.service.PoliticaCancelacionService politicaCancelacionService;

    private CitaService service;

    private final String MEDICO_ID = "doc-1";
    private final LocalDate FECHA_FUTURA = LocalDate.now().plusDays(3);
    private final String PACIENTE_ID = "paciente@piedrazul.com";
    private final Doctor DOCTOR_ACTIVO = new Doctor(MEDICO_ID, "Dra. Ana Martinez", true);

    @BeforeEach
    void setUp() {
        service = new CitaService(citaRepository, configuracionAgendaRepository, doctorRepository, terapistaRepository, userRepository, politicaCancelacionService);
    }

    @Test
    void obtenerFranjasDisponibles_retornaFranjasConDisponibilidadCorrecta() {
        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());

        Cita citaOcupada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByMedicoIdAndFecha(MEDICO_ID, FECHA_FUTURA))
                .thenReturn(List.of(citaOcupada));

        List<FranjaDTO> franjas = service.obtenerFranjasDisponibles(MEDICO_ID, FECHA_FUTURA);

        assertThat(franjas).isNotEmpty();
        FranjaDTO franja8am = franjas.stream()
                .filter(f -> f.getHora().equals(LocalTime.of(8, 0)))
                .findFirst()
                .orElseThrow();
        assertThat(franja8am.isDisponible()).isFalse();

        FranjaDTO franja830am = franjas.stream()
                .filter(f -> f.getHora().equals(LocalTime.of(8, 30)))
                .findFirst()
                .orElseThrow();
        assertThat(franja830am.isDisponible()).isTrue();
    }

    @Test
    void obtenerFranjasDisponibles_citaCancelada_liberaLaFranja() {
        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());
        Cita cancelada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.CANCELADA);
        when(citaRepository.findByMedicoIdAndFecha(MEDICO_ID, FECHA_FUTURA)).thenReturn(List.of(cancelada));

        List<FranjaDTO> franjas = service.obtenerFranjasDisponibles(MEDICO_ID, FECHA_FUTURA);

        FranjaDTO franja8am = franjas.stream()
                .filter(f -> f.getHora().equals(LocalTime.of(8, 0)))
                .findFirst()
                .orElseThrow();
        assertThat(franja8am.isDisponible()).isTrue();
    }

    @Test
    void obtenerFranjasDisponibles_conConfiguracionPersonalizada_generaFranjasSegunConfiguracion() {
        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));

        ConfiguracionAgenda customConfig = new ConfiguracionAgenda(
                "cfg-1",
                MEDICO_ID,
                new VentanaAgendamiento(4),
                new DiasAtencion(Set.of(FECHA_FUTURA.getDayOfWeek())),
                new FranjaHoraria(LocalTime.of(9, 0), LocalTime.of(12, 0)),
                new IntervaloCitas(20)
        );
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.of(customConfig));
        when(citaRepository.findByMedicoIdAndFecha(MEDICO_ID, FECHA_FUTURA)).thenReturn(Collections.emptyList());

        List<FranjaDTO> franjas = service.obtenerFranjasDisponibles(MEDICO_ID, FECHA_FUTURA);

        // De 9:00 a 12:00 con intervalos de 20 min son 9 franjas: 09:00, 09:20, 09:40, 10:00, 10:20, 10:40, 11:00, 11:20, 11:40
        assertThat(franjas).hasSize(9);
        assertThat(franjas.get(0).getHora()).isEqualTo(LocalTime.of(9, 0));
        assertThat(franjas.get(1).getHora()).isEqualTo(LocalTime.of(9, 20));
        assertThat(franjas.get(8).getHora()).isEqualTo(LocalTime.of(11, 40));
        assertThat(franjas).allMatch(FranjaDTO::isDisponible);
    }

    @Test
    void obtenerFranjasDisponibles_diaNoLaboralDelMedico_retornaListaVacia() {
        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));

        // Asignar un día diferente al día de la fecha consultada
        DayOfWeek otroDia = FECHA_FUTURA.getDayOfWeek() == DayOfWeek.MONDAY ? DayOfWeek.FRIDAY : DayOfWeek.MONDAY;
        ConfiguracionAgenda customConfig = new ConfiguracionAgenda(
                "cfg-1",
                MEDICO_ID,
                new VentanaAgendamiento(4),
                new DiasAtencion(Set.of(otroDia)),
                new FranjaHoraria(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                new IntervaloCitas(30)
        );
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.of(customConfig));

        List<FranjaDTO> franjas = service.obtenerFranjasDisponibles(MEDICO_ID, FECHA_FUTURA);

        assertThat(franjas).isEmpty();
    }

    @Test
    void obtenerFranjasDisponibles_fechaExcedeVentana_lanzaExcepcion() {
        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));

        ConfiguracionAgenda customConfig = new ConfiguracionAgenda(
                "cfg-1",
                MEDICO_ID,
                new VentanaAgendamiento(1), // Máximo 1 semana
                new DiasAtencion(Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)),
                new FranjaHoraria(LocalTime.of(8, 0), LocalTime.of(17, 0)),
                new IntervaloCitas(30)
        );
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.of(customConfig));

        LocalDate fechaLejana = LocalDate.now().plusWeeks(2);

        assertThatThrownBy(() -> service.obtenerFranjasDisponibles(MEDICO_ID, fechaLejana))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("excede la ventana de agendamiento permitida");
    }

    @Test
    void obtenerFranjasDisponibles_fechaPasada_lanzaExcepcion() {
        LocalDate fechaPasada = LocalDate.now().minusDays(1);

        assertThatThrownBy(() -> service.obtenerFranjasDisponibles(MEDICO_ID, fechaPasada))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No se pueden consultar fechas pasadas");
    }

    @Test
    void obtenerFranjasDisponibles_medicoInexistenteOInactivo_lanzaExcepcion() {
        when(doctorRepository.findById("doc-inexistente")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerFranjasDisponibles("doc-inexistente", FECHA_FUTURA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El medico/terapista seleccionado no esta disponible");
    }

    @Test
    void agendarCita_franjaDisponible_guardaYRetornaDTO() {
        LocalTime hora = LocalTime.of(9, 0);
        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora);

        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());
        when(citaRepository.existsByMedicoIdAndFechaAndHoraAndEstadoNot(MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.CANCELADA))
                .thenReturn(false);

        Cita citaGuardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        citaGuardada.setId(10L);
        when(citaRepository.save(any(Cita.class))).thenReturn(citaGuardada);

        CitaDTO dto = service.agendarCita(request, PACIENTE_ID);

        assertThat(dto.getId()).isEqualTo(10L);
        assertThat(dto.getPacienteId()).isEqualTo(PACIENTE_ID);
        assertThat(dto.getEstado()).isEqualTo(EstadoCita.PENDIENTE);
    }

    @Test
    void agendarCita_franjaOcupada_lanzaFranjaNoDisponibleException() {
        LocalTime hora = LocalTime.of(9, 0);
        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora);

        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());
        when(citaRepository.existsByMedicoIdAndFechaAndHoraAndEstadoNot(MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.CANCELADA))
                .thenReturn(true);

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(FranjaNoDisponibleException.class)
                .hasMessageContaining("ya está ocupada");
    }

    @Test
    void agendarCita_horaFueraDeFranjaHoraria_lanzaExcepcion() {
        LocalTime horaInvalida = LocalTime.of(7, 30); // Antes de las 8:00
        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, horaInvalida);

        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("La hora debe estar entre");
    }

    @Test
    void agendarCita_horaNoAlineadaConIntervalo_lanzaExcepcion() {
        LocalTime horaDesalineada = LocalTime.of(8, 15); // Intervalo por defecto es 30 min (8:00, 8:30)
        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, horaDesalineada);

        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La hora seleccionada no corresponde a un intervalo valido");
    }

    @Test
    void agendarCita_diaNoLaboral_lanzaExcepcion() {
        DayOfWeek otroDia = FECHA_FUTURA.getDayOfWeek() == DayOfWeek.MONDAY ? DayOfWeek.FRIDAY : DayOfWeek.MONDAY;
        ConfiguracionAgenda customConfig = new ConfiguracionAgenda(
                "cfg-1",
                MEDICO_ID,
                new VentanaAgendamiento(4),
                new DiasAtencion(Set.of(otroDia)),
                new FranjaHoraria(LocalTime.of(8, 0), LocalTime.of(17, 0)),
                new IntervaloCitas(30)
        );

        when(doctorRepository.findById(MEDICO_ID)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(MEDICO_ID)).thenReturn(Optional.of(customConfig));

        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, LocalTime.of(9, 0));

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El medico no atiende en el dia seleccionado");
    }

    @Test
    void obtenerMisCitas_retornaListaDeCitasDelPaciente() {
        Cita cita = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(10, 0), EstadoCita.CONFIRMADA);
        cita.setId(1L);
        when(citaRepository.findByPacienteId(PACIENTE_ID)).thenReturn(List.of(cita));

        List<CitaDTO> misCitas = service.obtenerMisCitas(PACIENTE_ID);

        assertThat(misCitas).hasSize(1);
        assertThat(misCitas.get(0).getId()).isEqualTo(1L);
    }

    @Test
    void listarPorCedulaPaciente_conDoctoresYTerapistas_resuelveNombresConEspecialidadYFallbackId() {
        User paciente = new User("pac-1", "Ana Ruiz", PACIENTE_ID, "1061000001", "3001112233", "hash", RoleEnum.PATIENT);
        Cita citaDoctor = new Cita(PACIENTE_ID, "doc-5", LocalDate.of(2026, 11, 7), LocalTime.of(14, 0), EstadoCita.CONFIRMADA);
        citaDoctor.setId(1L);
        Cita citaTerapista = new Cita(PACIENTE_ID, "ter-001", LocalDate.of(2026, 11, 5), LocalTime.of(10, 0), EstadoCita.PENDIENTE);
        citaTerapista.setId(2L);
        Cita citaTerapistaSinEsp = new Cita(PACIENTE_ID, "ter-002", LocalDate.of(2026, 11, 3), LocalTime.of(9, 0), EstadoCita.COMPLETADA);
        citaTerapistaSinEsp.setId(3L);
        Cita citaDesconocida = new Cita(PACIENTE_ID, "desconocido-99", LocalDate.of(2026, 11, 1), LocalTime.of(8, 0), EstadoCita.CANCELADA);
        citaDesconocida.setId(4L);

        when(userRepository.findByNumeroIdentificacion("1061000001")).thenReturn(Optional.of(paciente));
        when(citaRepository.findByPacienteIdOrderByFechaDescHoraDesc("pac-1")).thenReturn(Collections.emptyList());
        when(citaRepository.findByPacienteIdOrderByFechaDescHoraDesc(PACIENTE_ID))
                .thenReturn(List.of(citaDoctor, citaTerapista, citaTerapistaSinEsp, citaDesconocida));

        when(doctorRepository.findById("doc-5")).thenReturn(Optional.of(new Doctor("doc-5", "Dr. Carlos Gomez", true)));
        when(doctorRepository.findById("ter-001")).thenReturn(Optional.empty());
        when(terapistaRepository.findById("ter-001"))
                .thenReturn(Optional.of(new TerapistaJpaEntity("ter-001", "u-ter-1", "Dra. Ana Terapista", "Terapia Física")));
        when(doctorRepository.findById("ter-002")).thenReturn(Optional.empty());
        when(terapistaRepository.findById("ter-002"))
                .thenReturn(Optional.of(new TerapistaJpaEntity("ter-002", "u-ter-2", "Dr. Luis Perez", "")));
        when(doctorRepository.findById("desconocido-99")).thenReturn(Optional.empty());
        when(terapistaRepository.findById("desconocido-99")).thenReturn(Optional.empty());

        List<CitaDTO> respuesta = service.listarPorCedulaPaciente("1061000001");

        assertThat(respuesta).hasSize(4);
        assertThat(respuesta)
                .extracting(CitaDTO::getPacienteNombre)
                .containsOnly("Ana Ruiz");
        assertThat(respuesta)
                .extracting(CitaDTO::getMedicoNombre)
                .containsExactly(
                        "Dr. Carlos Gomez",
                        "Dra. Ana Terapista - Terapia Física",
                        "Dr. Luis Perez",
                        "desconocido-99");
    }

    @Test
    void agendarCita_pacienteConUnaCitaActiva_permiteAgendar() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita citaExistente = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(8, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(citaExistente));

        Cita guardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        guardada.setId(21L);
        when(citaRepository.save(any(Cita.class))).thenReturn(guardada);

        CitaDTO dto = service.agendarCita(new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora), PACIENTE_ID);

        assertThat(dto.getId()).isEqualTo(21L);
        verify(citaRepository).save(any(Cita.class));
    }

    @Test
    void agendarCita_pacienteConDosCitasActivasEnElFuturo_lanzaExcepcion() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita activa1 = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(9, 0), EstadoCita.PENDIENTE);
        Cita activa2 = new Cita(PACIENTE_ID, "doc-3", FECHA_FUTURA.plusDays(2), LocalTime.of(11, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(activa1, activa2));

        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora);

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(ReglaAgendamientoException.class)
                .hasMessage("El paciente ya tiene el límite de 2 citas activas permitidas");

        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void agendarCita_pacienteConDosCitasUnaCancelada_permiteAgendar() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita activa = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(9, 0), EstadoCita.CONFIRMADA);
        Cita canceladaMismoDiaYMedico = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.CANCELADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(activa, canceladaMismoDiaYMedico));

        Cita guardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        guardada.setId(22L);
        when(citaRepository.save(any(Cita.class))).thenReturn(guardada);

        CitaDTO dto = service.agendarCita(new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora), PACIENTE_ID);

        assertThat(dto.getId()).isEqualTo(22L);
        verify(citaRepository).save(any(Cita.class));
    }

    @Test
    void agendarCita_pacienteConDosCitasUnaEnElPasado_permiteAgendar() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita activa = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(9, 0), EstadoCita.PENDIENTE);
        Cita pasada = new Cita(PACIENTE_ID, MEDICO_ID, LocalDate.now().minusDays(1), LocalTime.of(8, 0), EstadoCita.COMPLETADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(activa, pasada));

        Cita guardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        guardada.setId(23L);
        when(citaRepository.save(any(Cita.class))).thenReturn(guardada);

        CitaDTO dto = service.agendarCita(new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora), PACIENTE_ID);

        assertThat(dto.getId()).isEqualTo(23L);
        verify(citaRepository).save(any(Cita.class));
    }

    @Test
    void agendarCita_pacienteConCitaHoyEnHoraPasadaYCitaCompletada_permiteAgendar() {
        LocalTime hora = LocalTime.of(10, 0);
        LocalDateTime ahoraFijo = LocalDateTime.of(LocalDate.now(), LocalTime.of(14, 0));
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita activa = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(9, 0), EstadoCita.CONFIRMADA);
        Cita hoyHoraPasada = new Cita(PACIENTE_ID, "doc-3", LocalDate.now(), LocalTime.of(10, 0), EstadoCita.PENDIENTE);
        Cita completadaHoy = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.COMPLETADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID)))
                .thenReturn(List.of(activa, hoyHoraPasada, completadaHoy));

        Cita guardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        guardada.setId(25L);
        when(citaRepository.save(any(Cita.class))).thenReturn(guardada);

        CitaDTO dto = service.agendarCita(
                new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora), PACIENTE_ID, ahoraFijo);

        assertThat(dto.getId()).isEqualTo(25L);
        verify(citaRepository).save(any(Cita.class));
    }

    @Test
    void agendarCita_mismoDiaYMismoMedico_lanzaExcepcion() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita citaMismoMedico = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(citaMismoMedico));

        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora);

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(ReglaAgendamientoException.class)
                .hasMessage("El paciente ya tiene una cita con este médico en esta fecha");

        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void agendarCita_mismoDiaYMedicoDiferente_permiteAgendar() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        Cita citaOtroMedico = new Cita(PACIENTE_ID, "doc-2", FECHA_FUTURA, LocalTime.of(8, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID))).thenReturn(List.of(citaOtroMedico));

        Cita guardada = new Cita(PACIENTE_ID, MEDICO_ID, FECHA_FUTURA, hora, EstadoCita.PENDIENTE);
        guardada.setId(24L);
        when(citaRepository.save(any(Cita.class))).thenReturn(guardada);

        CitaDTO dto = service.agendarCita(new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora), PACIENTE_ID);

        assertThat(dto.getId()).isEqualTo(24L);
        verify(citaRepository).save(any(Cita.class));
    }

    @Test
    void agendarCita_pacienteConCitaPorUuidYCitaPorEmail_cuentaAmbasYLanzaExcepcion() {
        LocalTime hora = LocalTime.of(10, 0);
        prepararMedicoYFranjaDisponibles(MEDICO_ID, FECHA_FUTURA, hora);
        User paciente = new User("uuid-pac-1", "Ana Ruiz", PACIENTE_ID, "1061000001", "3001112233", "hash", RoleEnum.PATIENT);
        when(userRepository.findByEmail(PACIENTE_ID)).thenReturn(Optional.of(paciente));

        Cita citaPorUuid = new Cita("uuid-pac-1", "doc-2", FECHA_FUTURA.plusDays(1), LocalTime.of(9, 0), EstadoCita.PENDIENTE);
        Cita citaPorEmail = new Cita(PACIENTE_ID, "doc-3", FECHA_FUTURA.plusDays(2), LocalTime.of(11, 0), EstadoCita.CONFIRMADA);
        when(citaRepository.findByPacienteIdIn(Set.of(PACIENTE_ID, "uuid-pac-1")))
                .thenReturn(List.of(citaPorUuid, citaPorEmail));

        AgendarCitaRequest request = new AgendarCitaRequest(MEDICO_ID, FECHA_FUTURA, hora);

        assertThatThrownBy(() -> service.agendarCita(request, PACIENTE_ID))
                .isInstanceOf(ReglaAgendamientoException.class)
                .hasMessage("El paciente ya tiene el límite de 2 citas activas permitidas");

        verify(citaRepository, never()).save(any(Cita.class));
    }

    private void prepararMedicoYFranjaDisponibles(String medicoId, LocalDate fecha, LocalTime hora) {
        when(doctorRepository.findById(medicoId)).thenReturn(Optional.of(DOCTOR_ACTIVO));
        when(configuracionAgendaRepository.findByDoctorId(medicoId)).thenReturn(Optional.empty());
        when(citaRepository.existsByMedicoIdAndFechaAndHoraAndEstadoNot(medicoId, fecha, hora, EstadoCita.CANCELADA))
                .thenReturn(false);
    }
}
