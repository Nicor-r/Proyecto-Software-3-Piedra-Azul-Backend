package com.piedrazul.api.scheduling.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;
import com.piedrazul.api.scheduling.exception.SchedulingException;
import com.piedrazul.api.scheduling.repository.PoliticaCancelacionRepository;

class PoliticaCancelacionServiceTest {

    /** Repositorio falso en memoria: simula la tabla de una sola fila. */
    private static class PoliticaCancelacionEnMemoria implements PoliticaCancelacionRepository {
        private PlazoCancelacion guardado;

        @Override
        public Optional<PlazoCancelacion> obtenerPlazo() {
            return Optional.ofNullable(guardado);
        }

        @Override
        public PlazoCancelacion guardarPlazo(PlazoCancelacion plazo) {
            this.guardado = plazo;
            return plazo;
        }
    }

    private PoliticaCancelacionEnMemoria repositorio;
    private PoliticaCancelacionService service;

    @BeforeEach
    void setUp() {
        repositorio = new PoliticaCancelacionEnMemoria();
        service = new PoliticaCancelacionService(repositorio, 48);
    }

    @Test
    void sinPlazoGuardado_usaElValorPorDefecto() {
        assertThat(service.obtenerPlazoVigente().getHoras()).isEqualTo(48);
    }

    @Test
    void elValorPorDefectoVieneDeLaConfiguracion_noDelCodigo() {
        PoliticaCancelacionService conOtroDefecto = new PoliticaCancelacionService(repositorio, 24);

        assertThat(conOtroDefecto.obtenerPlazoVigente().getHoras()).isEqualTo(24);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 24, 72, 720 })
    void actualizarPlazo_aplicaDeInmediato(int nuevasHoras) {
        service.actualizarPlazo(nuevasHoras);

        assertThat(service.obtenerPlazoVigente().getHoras()).isEqualTo(nuevasHoras);
    }

    @Test
    void actualizarPlazo_variasVeces_quedaElUltimo() {
        service.actualizarPlazo(24);
        service.actualizarPlazo(72);

        assertThat(service.obtenerPlazoVigente().getHoras()).isEqualTo(72);
    }

    @Test
    void actualizarPlazo_nulo_lanzaSchedulingException() {
        SchedulingException exception = assertThrows(SchedulingException.class,
                () -> service.actualizarPlazo(null));

        assertThat(exception.getMessage()).isEqualTo("El campo es obligatorio: plazo de cancelacion");
    }

    @Test
    void actualizarPlazo_fueraDeRango_lanzaExcepcion_yConservaElPlazoAnterior() {
        service.actualizarPlazo(24);

        assertThrows(SchedulingException.class, () -> service.actualizarPlazo(0));
        assertThat(service.obtenerPlazoVigente().getHoras()).isEqualTo(24);
    }

    @Test
    void valorPorDefectoInvalido_fallaAlCrearElServicio() {
        assertThrows(SchedulingException.class,
                () -> new PoliticaCancelacionService(repositorio, 0));
    }
}