package com.piedrazul.api.citas.exception;

/**
 * Excepción de dominio lanzada cuando un intento de agendamiento incumple
 * las reglas de negocio de límites por paciente (CR-05).
 */
public class ReglaAgendamientoException extends RuntimeException {

    public ReglaAgendamientoException(String message) {
        super(message);
    }
}
