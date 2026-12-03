package com.piedrazul.api.citas.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.piedrazul.api.citas.exception.ReglaAgendamientoException;

/**
 * Reglas puras de dominio para validar los límites de agendamiento de un paciente (CR-05).
 */
public class ReglasAgendamiento {

    public static final int MAX_CITAS_ACTIVAS = Cita.MAX_CITAS_ACTIVAS;

    public void validarAgendamiento(
            List<Cita> citasPaciente,
            String medicoId,
            LocalDate fechaCita,
            LocalDateTime ahora) {
        if (citasPaciente == null || citasPaciente.isEmpty()) {
            return;
        }

        if (contarCitasActivas(citasPaciente, ahora) >= MAX_CITAS_ACTIVAS) {
            throw new ReglaAgendamientoException(
                    "El paciente ya tiene el límite de " + MAX_CITAS_ACTIVAS + " citas activas permitidas");
        }

        if (tieneCitaEnFechaConMedico(citasPaciente, medicoId, fechaCita)) {
            throw new ReglaAgendamientoException(
                    "El paciente ya tiene una cita con este médico en esta fecha");
        }
    }

    public long contarCitasActivas(List<Cita> citasPaciente, LocalDateTime ahora) {
        if (citasPaciente == null || citasPaciente.isEmpty()) {
            return 0;
        }
        return citasPaciente.stream()
                .filter(cita -> cita != null && cita.esActivaEn(ahora))
                .count();
    }

    public boolean tieneCitaEnFechaConMedico(List<Cita> citasPaciente, String medicoId, LocalDate fecha) {
        if (citasPaciente == null || citasPaciente.isEmpty()) {
            return false;
        }
        return citasPaciente.stream()
                .anyMatch(cita -> cita != null && cita.esVigenteConMedicoEnFecha(medicoId, fecha));
    }
}
