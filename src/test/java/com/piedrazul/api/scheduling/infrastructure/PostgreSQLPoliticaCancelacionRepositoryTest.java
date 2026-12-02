package com.piedrazul.api.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;

@ExtendWith(MockitoExtension.class)
class PostgreSQLPoliticaCancelacionRepositoryTest {

    @Mock
    private SpringDataPoliticaCancelacionRepository springDataRepository;

    private PostgreSQLPoliticaCancelacionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new PostgreSQLPoliticaCancelacionRepository(springDataRepository);
    }

    @Test
    void obtenerPlazo_sinFilaGuardada_retornaVacio() {
        when(springDataRepository.findById(PoliticaCancelacionJpaEntity.ID_UNICO))
                .thenReturn(Optional.empty());

        assertThat(repository.obtenerPlazo()).isEmpty();
    }

    @Test
    void obtenerPlazo_conFilaGuardada_retornaElPlazo() {
        when(springDataRepository.findById(PoliticaCancelacionJpaEntity.ID_UNICO))
                .thenReturn(Optional.of(new PoliticaCancelacionJpaEntity(1, 24)));

        assertThat(repository.obtenerPlazo()).contains(new PlazoCancelacion(24));
    }

    @Test
    void guardarPlazo_siempreUsaLaMismaFila() {
        when(springDataRepository.save(any(PoliticaCancelacionJpaEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PlazoCancelacion guardado = repository.guardarPlazo(new PlazoCancelacion(72));

        ArgumentCaptor<PoliticaCancelacionJpaEntity> captor =
                ArgumentCaptor.forClass(PoliticaCancelacionJpaEntity.class);
        verify(springDataRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(PoliticaCancelacionJpaEntity.ID_UNICO);
        assertThat(captor.getValue().getHorasMinimas()).isEqualTo(72);
        assertThat(guardado).isEqualTo(new PlazoCancelacion(72));
    }
}