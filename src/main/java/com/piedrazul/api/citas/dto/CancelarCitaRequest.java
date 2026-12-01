package com.piedrazul.api.citas.dto;

import com.piedrazul.api.citas.domain.MotivoCancelacion;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PUT /api/citas/{id}/cancelar} (RF6 + CR-01).
 * El motivo se elige de una lista; {@code detalle} solo es obligatorio si el motivo es OTRO
 * (esa regla la valida {@code Cita.cancelar}).
 */
public class CancelarCitaRequest {

    @NotNull(message = "Debe seleccionar el motivo de la cancelación")
    private MotivoCancelacion motivo;

    @Size(max = 500, message = "El motivo escrito no puede superar los 500 caracteres")
    private String detalle;

    public CancelarCitaRequest() {
    }

    public CancelarCitaRequest(MotivoCancelacion motivo, String detalle) {
        this.motivo = motivo;
        this.detalle = detalle;
    }

    public MotivoCancelacion getMotivo() {
        return motivo;
    }

    public void setMotivo(MotivoCancelacion motivo) {
        this.motivo = motivo;
    }

    public String getDetalle() {
        return detalle;
    }

    public void setDetalle(String detalle) {
        this.detalle = detalle;
    }
}