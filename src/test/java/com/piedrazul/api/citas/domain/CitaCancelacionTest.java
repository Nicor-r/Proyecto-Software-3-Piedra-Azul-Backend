package com.piedrazul.api.citas.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.piedrazul.api.citas.exception.CancelacionNoPermitidaException;

/**
 * Pruebas de la regla de cancelación (RF6 + CR-01).
 * El plazo NO está fijo: cada prueba indica con qué plazo (en horas) se evalúa.
 */
class CitaCancelacionTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 20, 10, 0);
    private static final int PLAZO_48 = 48;

    private Cita citaEn(LocalDateTime inicio, EstadoCita estado) {
        return new Cita("pac-1", "doc-1", inicio.toLocalDate(), inicio.toLocalTime(), estado);
    }

    // ------------------------------------------------ plazo configurable, con varios plazos

    @ParameterizedTest(name = "plazo de {0} horas: justo en el límite se permite")
    @ValueSource(ints = { 1, 24, 48, 72, 720 })
    void justoEnElLimiteDelPlazo_sePermite(int horas) {
        Cita cita = citaEn(AHORA.plusHours(horas), EstadoCita.CONFIRMADA);

        cita.cancelar(MotivoCancelacion.VIAJE, null, horas, AHORA);

        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CANCELADA);
    }

    @ParameterizedTest(name = "plazo de {0} horas: un minuto antes del límite se rechaza")
    @ValueSource(ints = { 1, 24, 48, 72, 720 })
    void unMinutoAntesDelLimite_seRechaza_yElMensajeMuestraElPlazoVigente(int horas) {
        Cita cita = citaEn(AHORA.plusHours(horas).minusMinutes(1), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.SALUD, null, horas, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class)
                .hasMessageContaining(horas + " hora");
        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        assertThat(cita.getTipoMotivoCancelacion()).isNull();
        assertThat(cita.getMotivoCancelacion()).isNull();
        assertThat(cita.getFechaCancelacion()).isNull();
    }

    @ParameterizedTest(name = "cita dentro de 36 horas con plazo de {0} horas: ¿se permite? {1}")
    @CsvSource({ "24, true", "36, true", "48, false", "72, false" })
    void laMismaCita_sePermiteONo_segunElPlazoConfigurado(int horas, boolean sePermite) {
        Cita cita = citaEn(AHORA.plusHours(36), EstadoCita.CONFIRMADA);

        if (sePermite) {
            cita.cancelar(MotivoCancelacion.TRABAJO, null, horas, AHORA);
            assertThat(cita.getEstado()).isEqualTo(EstadoCita.CANCELADA);
        } else {
            assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.TRABAJO, null, horas, AHORA))
                    .isInstanceOf(CancelacionNoPermitidaException.class);
            assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        }
    }

    // ------------------------------------------------ motivo elegido de una lista

    @ParameterizedTest(name = "motivo {0}: no exige detalle")
    @EnumSource(value = MotivoCancelacion.class, names = { "VIAJE", "SALUD", "TRABAJO" })
    void motivoDeLaLista_noExigeDetalle_yGuardaSuNombre(MotivoCancelacion motivo) {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.CONFIRMADA);

        cita.cancelar(motivo, null, PLAZO_48, AHORA);

        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CANCELADA);
        assertThat(cita.getTipoMotivoCancelacion()).isEqualTo(motivo);
        assertThat(cita.getMotivoCancelacion()).isEqualTo(motivo.getEtiqueta());
        assertThat(cita.getFechaCancelacion()).isEqualTo(AHORA);
    }

    @Test
    void motivoOtro_conDetalle_guardaElTextoSinEspaciosSobrantes() {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.CONFIRMADA);

        cita.cancelar(MotivoCancelacion.OTRO, "  Me mudé de ciudad  ", PLAZO_48, AHORA);

        assertThat(cita.getTipoMotivoCancelacion()).isEqualTo(MotivoCancelacion.OTRO);
        assertThat(cita.getMotivoCancelacion()).isEqualTo("Me mudé de ciudad");
    }

    @ParameterizedTest(name = "motivo Otro con detalle \"{0}\": se rechaza")
    @NullAndEmptySource
    @ValueSource(strings = { "   " })
    void motivoOtro_sinDetalle_seRechaza(String detalle) {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.OTRO, detalle, PLAZO_48, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class)
                .hasMessageContaining("Otro");
        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
    }

    @Test
    void sinMotivo_seRechaza() {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> cita.cancelar(null, null, PLAZO_48, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class)
                .hasMessageContaining("motivo");
        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
    }

    // ------------------------------------------------ estados que no se pueden cancelar

    @Test
    void citaEnElPasado_seRechaza() {
        Cita cita = citaEn(AHORA.minusDays(1), EstadoCita.CONFIRMADA);

        assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.VIAJE, null, PLAZO_48, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class);
    }

    @Test
    void citaYaCancelada_seRechaza() {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.CANCELADA);

        assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.VIAJE, null, PLAZO_48, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class)
                .hasMessageContaining("ya se encuentra cancelada");
    }

    @Test
    void citaCompletada_seRechaza() {
        Cita cita = citaEn(AHORA.plusDays(5), EstadoCita.COMPLETADA);

        assertThatThrownBy(() -> cita.cancelar(MotivoCancelacion.VIAJE, null, PLAZO_48, AHORA))
                .isInstanceOf(CancelacionNoPermitidaException.class)
                .hasMessageContaining("completada");
    }
}