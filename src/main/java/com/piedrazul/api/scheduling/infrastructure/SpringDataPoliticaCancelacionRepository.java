package com.piedrazul.api.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @file SpringDataPoliticaCancelacionRepository.java
 * @brief Repositorio Spring Data JPA para {@link PoliticaCancelacionJpaEntity}.
 */
public interface SpringDataPoliticaCancelacionRepository
        extends JpaRepository<PoliticaCancelacionJpaEntity, Integer> {
}