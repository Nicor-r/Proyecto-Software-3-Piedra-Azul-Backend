package com.piedrazul.api.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.piedrazul.api.scheduling.exception.SchedulingException;

class PlazoCancelacionTest {

    @ParameterizedTest
    @ValueSource(ints = { 1, 24, 48, 72, 720 })
    void horasDentroDelRango_seCreaCorrectamente(int horas) {
        PlazoCancelacion plazo = new PlazoCancelacion(horas);

        assertThat(plazo.getHoras()).isEqualTo(horas);
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1, 721, 1000 })
    void horasFueraDelRango_lanzaSchedulingException(int horas) {
        SchedulingException exception = assertThrows(SchedulingException.class,
                () -> new PlazoCancelacion(horas));

        assertThat(exception.getMessage())
                .isEqualTo("El plazo de cancelacion debe ser un numero entero entre 1 y 720 horas");
    }

    @Test
    void dosPlazosConLasMismasHoras_sonIguales() {
        assertThat(new PlazoCancelacion(48)).isEqualTo(new PlazoCancelacion(48));
        assertThat(new PlazoCancelacion(48)).isNotEqualTo(new PlazoCancelacion(24));
    }
}