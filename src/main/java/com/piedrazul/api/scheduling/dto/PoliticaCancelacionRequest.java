package com.piedrazul.api.scheduling.dto;

/**
 * @file PoliticaCancelacionRequest.java
 * @brief Cuerpo de {@code PUT /api/admin/politica-cancelacion} (CR-01).
 */
public class PoliticaCancelacionRequest {

    private Integer horasMinimas;

    public PoliticaCancelacionRequest() {
    }

    public PoliticaCancelacionRequest(Integer horasMinimas) {
        this.horasMinimas = horasMinimas;
    }

    public Integer getHorasMinimas() {
        return horasMinimas;
    }

    public void setHorasMinimas(Integer horasMinimas) {
        this.horasMinimas = horasMinimas;
    }
}