package com.piedrazul.api.citas.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.piedrazul.api.citas.exception.CancelacionNoPermitidaException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "citas")
public class Cita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paciente_id", nullable = false)
    private String pacienteId;

    @Column(name = "medico_id", nullable = false)
    private String medicoId;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private LocalTime hora;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCita estado;

    @Column(name = "motivo_cancelacion", length = 500)
    private String motivoCancelacion;

    @Column(name = "fecha_cancelacion")
    private LocalDateTime fechaCancelacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_motivo_cancelacion", length = 20)
    private MotivoCancelacion tipoMotivoCancelacion;

    public Cita() {
    }

    public Cita(String pacienteId, String medicoId, LocalDate fecha, LocalTime hora, EstadoCita estado) {
        this.pacienteId = pacienteId;
        this.medicoId = medicoId;
        this.fecha = fecha;
        this.hora = hora;
        this.estado = estado;
    }

    /** Límite máximo de citas activas permitidas por paciente (CR-05). */
    public static final int MAX_CITAS_ACTIVAS = 2;

    /**
     * Indica si la cita se considera activa respecto al instante {@code ahora}:
     * su estado debe ser {@code PENDIENTE} o {@code CONFIRMADA} y su fecha/hora no puede ser anterior a {@code ahora} (CR-05).
     */
    public boolean esActivaEn(LocalDateTime ahora) {
        if (fecha == null || ahora == null || !esEstadoActivo()) {
            return false;
        }
        if (hora == null) {
            return !fecha.isBefore(ahora.toLocalDate());
        }
        return !LocalDateTime.of(fecha, hora).isBefore(ahora);
    }

    /**
     * Indica si la cita corresponde a una reserva activa ({@code PENDIENTE} o {@code CONFIRMADA})
     * con el médico/terapista y fecha indicados (CR-05).
     */
    public boolean esVigenteConMedicoEnFecha(String medicoId, LocalDate fecha) {
        return esEstadoActivo()
                && medicoId != null
                && fecha != null
                && medicoId.equals(this.medicoId)
                && fecha.equals(this.fecha);
    }

    private boolean esEstadoActivo() {
        return estado == EstadoCita.PENDIENTE || estado == EstadoCita.CONFIRMADA;
    }

    /**
     * Cancela la cita si cumple las reglas de negocio (RF6 + CR-01):
     * - el motivo se elige de una lista; si es OTRO, el detalle es obligatorio;
     * - la cita no debe estar ya cancelada ni completada;
     * - deben faltar al menos {@code horasMinimas} horas para su inicio.
     * Ese plazo NO está fijo aquí: lo define el administrador y llega como
     * parámetro.
     */
    public void cancelar(MotivoCancelacion motivo, String detalle, int horasMinimas, LocalDateTime ahora) {
        if (motivo == null) {
            throw new CancelacionNoPermitidaException("Debe seleccionar el motivo de la cancelación");
        }
        if (motivo.requiereDetalle() && (detalle == null || detalle.isBlank())) {
            throw new CancelacionNoPermitidaException(
                    "Si el motivo es «Otro», debe escribir el motivo de la cancelación");
        }
        if (estado == EstadoCita.CANCELADA) {
            throw new CancelacionNoPermitidaException("La cita ya se encuentra cancelada");
        }
        if (estado == EstadoCita.COMPLETADA) {
            throw new CancelacionNoPermitidaException("No se puede cancelar una cita ya completada");
        }
        LocalDateTime inicio = LocalDateTime.of(fecha, hora);
        if (inicio.isBefore(ahora.plusHours(horasMinimas))) {
            throw new CancelacionNoPermitidaException(
                    "Solo se puede cancelar una cita con al menos " + textoHoras(horasMinimas)
                            + " de anticipación");
        }
        this.estado = EstadoCita.CANCELADA;
        this.tipoMotivoCancelacion = motivo;
        this.motivoCancelacion = motivo.requiereDetalle() ? detalle.trim() : motivo.getEtiqueta();
        this.fechaCancelacion = ahora;
    }

    /** "1 hora" o "48 horas". */
    private static String textoHoras(int horas) {
        return horas == 1 ? "1 hora" : horas + " horas";
    }

    // Getters y Setters (sin cambios)
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPacienteId() {
        return pacienteId;
    }

    public void setPacienteId(String pacienteId) {
        this.pacienteId = pacienteId;
    }

    public String getMedicoId() {
        return medicoId;
    }

    public void setMedicoId(String medicoId) {
        this.medicoId = medicoId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public LocalTime getHora() {
        return hora;
    }

    public void setHora(LocalTime hora) {
        this.hora = hora;
    }

    public EstadoCita getEstado() {
        return estado;
    }

    public void setEstado(EstadoCita estado) {
        this.estado = estado;
    }

    public String getMotivoCancelacion() {
        return motivoCancelacion;
    }

    public LocalDateTime getFechaCancelacion() {
        return fechaCancelacion;
    }

    public MotivoCancelacion getTipoMotivoCancelacion() {
        return tipoMotivoCancelacion;
    }
}
