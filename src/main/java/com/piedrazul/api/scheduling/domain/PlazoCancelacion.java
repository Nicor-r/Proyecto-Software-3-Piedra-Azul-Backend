package com.piedrazul.api.scheduling.domain;

import java.util.Objects;

import com.piedrazul.api.scheduling.exception.SchedulingException;

/**
 * @file PlazoCancelacion.java
 * @brief Value Object que representa el plazo mínimo, en horas, con el que un
 *        paciente puede cancelar una cita (CR-01).
 *
 * @details
 *          Invariante: las horas deben estar entre {@value #HORAS_MINIMAS} y
 *          {@value #HORAS_MAXIMAS} (30 días).
 *
 *          El valor NO está fijo en el código: lo define el administrador y se
 *          guarda en la base de datos. Esta clase solo garantiza que el valor sea
 *          válido.
 */
public final class PlazoCancelacion {

    public static final int HORAS_MINIMAS = 1;
    public static final int HORAS_MAXIMAS = 720;

    private final int horas;

    /**
     * @brief Crea el plazo de cancelación a partir del número de horas.
     *
     * @param horas Horas mínimas de anticipación. Debe estar entre 1 y 720.
     * @throws SchedulingException Si {@code horas} está fuera del rango permitido.
     */
    public PlazoCancelacion(int horas) {
        if (horas < HORAS_MINIMAS || horas > HORAS_MAXIMAS) {
            throw new SchedulingException(
                    "El plazo de cancelacion debe ser un numero entero entre "
                            + HORAS_MINIMAS + " y " + HORAS_MAXIMAS + " horas");
        }
        this.horas = horas;
    }

    public int getHoras() {
        return horas;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (!(o instanceof PlazoCancelacion))
            return false;
        PlazoCancelacion that = (PlazoCancelacion) o;
        return horas == that.horas;
    }

    @Override
    public int hashCode() {
        return Objects.hash(horas);
    }
}