package com.piedrazul.api.scheduling.dto;

/**
 * @file PoliticaCancelacionResponse.java
 * @brief Respuesta con el plazo de cancelación vigente (CR-01).
 */
public class PoliticaCancelacionResponse {

    private final int horasMinimas;

    public PoliticaCancelacionResponse(int horasMinimas) {
        this.horasMinimas = horasMinimas;
    }

    public int getHorasMinimas() {
        return horasMinimas;
    }
}