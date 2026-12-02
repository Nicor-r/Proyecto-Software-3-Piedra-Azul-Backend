package com.piedrazul.api.scheduling.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;
import com.piedrazul.api.scheduling.exception.SchedulingException;
import com.piedrazul.api.scheduling.repository.PoliticaCancelacionRepository;

/**
 * @file PoliticaCancelacionService.java
 * @brief Servicio de la política de cancelación de citas (CR-01).
 *
 * @details
 * Responde cuál es el plazo mínimo de cancelación vigente y permite que el
 * administrador lo cambie. El plazo se lee de la base de datos en cada consulta,
 * por eso un cambio aplica de inmediato, sin volver a desplegar.
 *
 * Si el administrador nunca lo ha configurado, se usa el valor por defecto
 * definido en {@code app.cancelacion.plazo-horas-por-defecto} (48 horas).
 */
@Service
public class PoliticaCancelacionService {

    private final PoliticaCancelacionRepository politicaCancelacionRepository;
    private final PlazoCancelacion plazoPorDefecto;

    /**
     * @param politicaCancelacionRepository Puerto de persistencia de la política.
     * @param horasPorDefecto Plazo a usar mientras el administrador no configure uno.
     * @throws SchedulingException Si el valor por defecto configurado es inválido.
     */
    public PoliticaCancelacionService(PoliticaCancelacionRepository politicaCancelacionRepository,
            @Value("${app.cancelacion.plazo-horas-por-defecto}") int horasPorDefecto) {
        this.politicaCancelacionRepository = politicaCancelacionRepository;
        this.plazoPorDefecto = new PlazoCancelacion(horasPorDefecto);
    }

    /**
     * @brief Plazo de cancelación vigente en este momento.
     *
     * @return El plazo guardado por el administrador o, si no hay ninguno, el de por defecto.
     */
    public PlazoCancelacion obtenerPlazoVigente() {
        return politicaCancelacionRepository.obtenerPlazo().orElse(plazoPorDefecto);
    }

    /**
     * @brief Cambia el plazo de cancelación. Aplica desde la siguiente cancelación.
     *
     * @param horas Nuevo plazo en horas (1 a 720).
     * @return El plazo guardado.
     * @throws SchedulingException Si {@code horas} es nulo o está fuera del rango.
     */
    public PlazoCancelacion actualizarPlazo(Integer horas) {
        if (horas == null) {
            throw new SchedulingException("El campo es obligatorio: plazo de cancelacion");
        }
        return politicaCancelacionRepository.guardarPlazo(new PlazoCancelacion(horas));
    }
}