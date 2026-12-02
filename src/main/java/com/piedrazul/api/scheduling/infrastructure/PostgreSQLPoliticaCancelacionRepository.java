package com.piedrazul.api.scheduling.infrastructure;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;
import com.piedrazul.api.scheduling.repository.PoliticaCancelacionRepository;

/**
 * @file PostgreSQLPoliticaCancelacionRepository.java
 * @brief Adaptador que implementa {@link PoliticaCancelacionRepository} sobre
 *        PostgreSQL vía Spring Data JPA (CR-01).
 *
 * @details
 * Siempre trabaja con la misma fila ({@link PoliticaCancelacionJpaEntity#ID_UNICO}):
 * guardar de nuevo reemplaza el valor anterior.
 */
@Repository
public class PostgreSQLPoliticaCancelacionRepository implements PoliticaCancelacionRepository {

    private final SpringDataPoliticaCancelacionRepository springDataRepository;

    public PostgreSQLPoliticaCancelacionRepository(SpringDataPoliticaCancelacionRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<PlazoCancelacion> obtenerPlazo() {
        return springDataRepository.findById(PoliticaCancelacionJpaEntity.ID_UNICO)
                .map(entity -> new PlazoCancelacion(entity.getHorasMinimas()));
    }

    @Override
    public PlazoCancelacion guardarPlazo(PlazoCancelacion plazo) {
        PoliticaCancelacionJpaEntity entity =
                new PoliticaCancelacionJpaEntity(PoliticaCancelacionJpaEntity.ID_UNICO, plazo.getHoras());
        PoliticaCancelacionJpaEntity guardada = springDataRepository.save(entity);
        return new PlazoCancelacion(guardada.getHorasMinimas());
    }
}