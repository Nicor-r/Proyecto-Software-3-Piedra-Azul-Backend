package com.piedrazul.api.citas.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CitaActivaTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 2, 14, 0);

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "PENDIENTE", "CONFIRMADA" })
    void esActivaEn_fechaFuturaYEstadoActivo_retornaTrue(EstadoCita estado) {
        Cita cita = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate().plusDays(1), LocalTime.of(9, 0), estado);

        assertThat(cita.esActivaEn(AHORA)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "PENDIENTE", "CONFIRMADA" })
    void esActivaEn_hoyEnHoraFuturaOExacta_retornaTrue(EstadoCita estado) {
        Cita exacta = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate(), AHORA.toLocalTime(), estado);
        Cita futuraHoy = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate(), AHORA.toLocalTime().plusMinutes(30), estado);

        assertThat(exacta.esActivaEn(AHORA)).isTrue();
        assertThat(futuraHoy.esActivaEn(AHORA)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "PENDIENTE", "CONFIRMADA" })
    void esActivaEn_hoyEnHoraPasada_retornaFalse(EstadoCita estado) {
        Cita citaPasadaHoy = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate(), AHORA.toLocalTime().minusMinutes(1), estado);

        assertThat(citaPasadaHoy.esActivaEn(AHORA)).isFalse();
    }

    @Test
    void esActivaEn_fechaPasada_retornaFalse() {
        Cita citaAyer = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate().minusDays(1), LocalTime.of(16, 0), EstadoCita.CONFIRMADA);

        assertThat(citaAyer.esActivaEn(AHORA)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "CANCELADA", "COMPLETADA" })
    void esActivaEn_estadoCanceladaOCompletada_retornaFalse(EstadoCita estado) {
        Cita citaFutura = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate().plusDays(2), LocalTime.of(10, 0), estado);
        Cita citaHoyFutura = new Cita("pac@test.com", "doc-1", AHORA.toLocalDate(), AHORA.toLocalTime().plusHours(1), estado);

        assertThat(citaFutura.esActivaEn(AHORA)).isFalse();
        assertThat(citaHoyFutura.esActivaEn(AHORA)).isFalse();
    }

    @Test
    void esActivaEn_parametrosNulos_retornaFalse() {
        Cita cita = new Cita("pac@test.com", "doc-1", null, LocalTime.of(9, 0), EstadoCita.PENDIENTE);

        assertThat(cita.esActivaEn(AHORA)).isFalse();
        assertThat(new Cita("pac@test.com", "doc-1", AHORA.toLocalDate(), LocalTime.of(9, 0), EstadoCita.PENDIENTE)
                .esActivaEn(null)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "PENDIENTE", "CONFIRMADA" })
    void esVigenteConMedicoEnFecha_mismoMedicoMismaFechaYEstadoActivo_retornaTrue(EstadoCita estado) {
        LocalDate fecha = LocalDate.of(2026, 12, 10);
        Cita cita = new Cita("pac@test.com", "doc-1", fecha, LocalTime.of(8, 0), estado);

        assertThat(cita.esVigenteConMedicoEnFecha("doc-1", fecha)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = { "CANCELADA", "COMPLETADA" })
    void esVigenteConMedicoEnFecha_estadoNoActivo_retornaFalse(EstadoCita estado) {
        LocalDate fecha = LocalDate.of(2026, 12, 10);
        Cita cita = new Cita("pac@test.com", "doc-1", fecha, LocalTime.of(8, 0), estado);

        assertThat(cita.esVigenteConMedicoEnFecha("doc-1", fecha)).isFalse();
    }

    @Test
    void esVigenteConMedicoEnFecha_otroMedicoOOtraFechaONulos_retornaFalse() {
        LocalDate fecha = LocalDate.of(2026, 12, 10);
        Cita cita = new Cita("pac@test.com", "doc-1", fecha, LocalTime.of(8, 0), EstadoCita.CONFIRMADA);

        assertThat(cita.esVigenteConMedicoEnFecha("doc-2", fecha)).isFalse();
        assertThat(cita.esVigenteConMedicoEnFecha("doc-1", fecha.plusDays(1))).isFalse();
        assertThat(cita.esVigenteConMedicoEnFecha(null, fecha)).isFalse();
        assertThat(cita.esVigenteConMedicoEnFecha("doc-1", null)).isFalse();
    }
}
