package com.piedrazul.api.citas.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.piedrazul.api.citas.exception.ReglaAgendamientoException;

class ReglasAgendamientoTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 2, 14, 0);
    private static final LocalDate FECHA_NUEVA = LocalDate.of(2026, 12, 5);

    private final ReglasAgendamiento reglas = new ReglasAgendamiento();

    @Test
    void validarAgendamiento_sinCitasOConUnaActiva_noLanzaExcepcion() {
        Cita unaActiva = new Cita("pac@test.com", "doc-2", FECHA_NUEVA.plusDays(1), LocalTime.of(9, 0), EstadoCita.PENDIENTE);

        assertThatCode(() -> reglas.validarAgendamiento(List.of(), "doc-1", FECHA_NUEVA, AHORA))
                .doesNotThrowAnyException();
        assertThatCode(() -> reglas.validarAgendamiento(List.of(unaActiva), "doc-1", FECHA_NUEVA, AHORA))
                .doesNotThrowAnyException();
    }

    @Test
    void validarAgendamiento_dosCitasActivasFuturas_lanzaReglaAgendamientoException() {
        Cita activa1 = new Cita("pac@test.com", "doc-2", AHORA.toLocalDate(), AHORA.toLocalTime().plusMinutes(30), EstadoCita.PENDIENTE);
        Cita activa2 = new Cita("pac@test.com", "doc-3", FECHA_NUEVA.plusDays(1), LocalTime.of(10, 0), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> reglas.validarAgendamiento(List.of(activa1, activa2), "doc-1", FECHA_NUEVA, AHORA))
                .isInstanceOf(ReglaAgendamientoException.class)
                .hasMessage("El paciente ya tiene el límite de 2 citas activas permitidas");
    }

    @Test
    void validarAgendamiento_citaDeHoyEnHoraPasadaOCitasCompletadasOCanceladas_noCuentanComoActivas() {
        Cita activa = new Cita("pac@test.com", "doc-2", FECHA_NUEVA.plusDays(1), LocalTime.of(9, 0), EstadoCita.CONFIRMADA);
        Cita hoyHoraPasada = new Cita("pac@test.com", "doc-3", AHORA.toLocalDate(), AHORA.toLocalTime().minusMinutes(5), EstadoCita.PENDIENTE);
        Cita completadaFutura = new Cita("pac@test.com", "doc-1", FECHA_NUEVA, LocalTime.of(8, 0), EstadoCita.COMPLETADA);
        Cita cancelada = new Cita("pac@test.com", "doc-1", FECHA_NUEVA, LocalTime.of(11, 0), EstadoCita.CANCELADA);

        assertThatCode(() -> reglas.validarAgendamiento(
                List.of(activa, hoyHoraPasada, completadaFutura, cancelada),
                "doc-1",
                FECHA_NUEVA,
                AHORA))
                .doesNotThrowAnyException();
    }

    @Test
    void validarAgendamiento_mismoDiaYMismoMedicoActivo_lanzaReglaAgendamientoException() {
        Cita mismaFechaYMedico = new Cita("pac@test.com", "doc-1", FECHA_NUEVA, LocalTime.of(8, 0), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> reglas.validarAgendamiento(List.of(mismaFechaYMedico), "doc-1", FECHA_NUEVA, AHORA))
                .isInstanceOf(ReglaAgendamientoException.class)
                .hasMessage("El paciente ya tiene una cita con este médico en esta fecha");
    }

    @Test
    void validarAgendamiento_mismoDiaYMedicoDiferente_noLanzaExcepcion() {
        Cita otroMedico = new Cita("pac@test.com", "doc-2", FECHA_NUEVA, LocalTime.of(8, 0), EstadoCita.PENDIENTE);

        assertThatCode(() -> reglas.validarAgendamiento(List.of(otroMedico), "doc-1", FECHA_NUEVA, AHORA))
                .doesNotThrowAnyException();
    }
}
