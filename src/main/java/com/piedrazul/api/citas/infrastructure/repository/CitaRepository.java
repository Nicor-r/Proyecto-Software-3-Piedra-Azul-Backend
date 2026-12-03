package com.piedrazul.api.citas.infrastructure.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.piedrazul.api.citas.domain.Cita;
import com.piedrazul.api.citas.domain.EstadoCita;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {

    // Buscar todas las citas de un médico en una fecha
    List<Cita> findByMedicoIdAndFecha(String medicoId, LocalDate fecha);

    List<Cita> findByMedicoIdAndFechaOrderByHoraAsc(String medicoId, LocalDate fecha);

    // Verificar si ya existe una cita en una franja específica
    boolean existsByMedicoIdAndFechaAndHora(String medicoId, LocalDate fecha, LocalTime hora);

    // Franja ocupada por una cita vigente: las canceladas liberan el espacio (RF6)
    boolean existsByMedicoIdAndFechaAndHoraAndEstadoNot(String medicoId, LocalDate fecha, LocalTime hora, EstadoCita estadoExcluido);

    // Opcional: buscar todas las citas de un paciente
    List<Cita> findByPacienteId(String pacienteId);

    // Unifica búsqueda de citas del paciente tanto por correo como por UUID heredado (CR-05)
    List<Cita> findByPacienteIdIn(Collection<String> pacienteIds);

    List<Cita> findByMedicoIdAndFechaBetween(String medicoId, LocalDate desde, LocalDate hasta);

    List<Cita> findByMedicoIdAndEstado(String medicoId, String estado);

    List<Cita> findByPacienteIdAndEstado(String pacienteId, String estado);

    // para filtrar el listado de un medico/fecha por estado especifico.
    List<Cita> findByMedicoIdAndFechaAndEstadoOrderByHoraAsc(String medicoId, LocalDate fecha, EstadoCita estado);

    // Buscar citas de un médico en todas las fechas
    List<Cita> findByMedicoIdOrderByFechaAscHoraAsc(String medicoId);

    List<Cita> findByMedicoIdAndEstadoOrderByFechaAscHoraAsc(String medicoId, EstadoCita estado);

    // Buscar citas de una fecha para cualquier médico
    List<Cita> findByFechaOrderByHoraAsc(LocalDate fecha);

    List<Cita> findByFechaAndEstadoOrderByHoraAsc(LocalDate fecha, EstadoCita estado);

    // Exportar: citas del medico/terapista en una fecha, ordenadas por hora
    // List<Cita> findByMedicoIdAndFechaOrderByHoraAsc(String medicoId, LocalDate fecha);

    // Historial: citas del paciente, mas recientes primero
    List<Cita> findByPacienteIdOrderByFechaDescHoraDesc(String pacienteId);

    // Reportes: citas en un rango de fechas excluyendo un estado (ej. CANCELADA)
    List<Cita> findByFechaBetweenAndEstadoNot(LocalDate desde, LocalDate hasta, EstadoCita estadoExcluido);

    List<Cita> findByMedicoIdAndFechaBetweenAndEstadoNot(String medicoId, LocalDate desde, LocalDate hasta, EstadoCita estadoExcluido);
}
