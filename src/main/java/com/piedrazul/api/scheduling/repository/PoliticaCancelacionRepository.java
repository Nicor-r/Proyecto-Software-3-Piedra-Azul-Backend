package com.piedrazul.api.scheduling.repository;

import java.util.Optional;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;

/**
 * @file PoliticaCancelacionRepository.java
 * @brief Puerto de persistencia de la política de cancelación (CR-01).
 *
 * @details
 * Guarda un único valor para todo el sistema: el plazo mínimo, en horas,
 * con el que un paciente puede cancelar una cita.
 */
public interface PoliticaCancelacionRepository {

    /**
     * @brief Obtiene el plazo guardado por el administrador.
     *
     * @return {@link Optional} con el plazo, o vacío si el administrador
     *         todavía no lo ha configurado.
     */
    Optional<PlazoCancelacion> obtenerPlazo();

    /**
     * @brief Guarda (crea o reemplaza) el plazo de cancelación.
     *
     * @param plazo Plazo válido a guardar.
     * @return El plazo guardado.
     */
    PlazoCancelacion guardarPlazo(PlazoCancelacion plazo);
}