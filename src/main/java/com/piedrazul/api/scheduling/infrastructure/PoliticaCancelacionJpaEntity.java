package com.piedrazul.api.scheduling.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * @file PoliticaCancelacionJpaEntity.java
 * @brief Entidad JPA que mapea la tabla {@code politica_cancelacion}.
 *
 * @details
 * La tabla tiene una sola fila (id = {@value #ID_UNICO}) porque la política
 * de cancelación es la misma para todo el sistema.
 */
@Entity
@Table(name = "politica_cancelacion")
public class PoliticaCancelacionJpaEntity {

    public static final int ID_UNICO = 1;

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private Integer id;

    @Column(name = "horas_minimas", nullable = false)
    private int horasMinimas;

    public PoliticaCancelacionJpaEntity() {
    }

    public PoliticaCancelacionJpaEntity(Integer id, int horasMinimas) {
        this.id = id;
        this.horasMinimas = horasMinimas;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public int getHorasMinimas() {
        return horasMinimas;
    }

    public void setHorasMinimas(int horasMinimas) {
        this.horasMinimas = horasMinimas;
    }
}