package com.piedrazul.api.citas.domain;

/**
 * Motivos de cancelación que el paciente puede elegir (CR-01).
 * Si elige {@link #OTRO}, debe escribir el motivo.
 */
public enum MotivoCancelacion {

    VIAJE("Viaje"),
    SALUD("Salud"),
    TRABAJO("Trabajo"),
    OTRO("Otro");

    private final String etiqueta;

    MotivoCancelacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Texto que se muestra al usuario, por ejemplo "Viaje". */
    public String getEtiqueta() {
        return etiqueta;
    }

    /** Solo "Otro" obliga a escribir el motivo. */
    public boolean requiereDetalle() {
        return this == OTRO;
    }
}