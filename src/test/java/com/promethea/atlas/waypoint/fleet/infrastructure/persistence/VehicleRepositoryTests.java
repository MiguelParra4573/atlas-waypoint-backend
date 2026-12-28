package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class VehicleRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired VehicleRepository repository;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    @Test
    void insertaYRecibeElIdGeneradoPorLaBase() {
        StepVerifier.create(repository.save(VehicleRows.nueva("ABC123", "VAN", 1200)))
                .assertNext(
                        guardado -> {
                            assertThat(guardado.id()).isNotNull();
                            assertThat(guardado.status()).isEqualTo(VehicleStatus.IDLE);
                            assertThat(guardado.createdAt()).isNotNull();
                        })
                .verifyComplete();
    }

    @Test
    void rechazaPlacaDuplicada() {
        repository.save(VehicleRows.nueva("DUP001", "TRUCK", 8000)).block();

        StepVerifier.create(repository.save(VehicleRows.nueva("DUP001", "VAN", 1000)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void leeElEstadoComoEnumerado() {
        UUID id = repository.save(VehicleRows.nueva("ENU001", "VAN", null)).block().id();

        StepVerifier.create(repository.findById(id))
                .assertNext(v -> assertThat(v.status()).isEqualTo(VehicleStatus.IDLE))
                .verifyComplete();
    }

    @Test
    void findOperativosExcluyeLosRetirados() {
        VehicleRow activo = repository.save(VehicleRows.nueva("OPE001", "VAN", null)).block();
        VehicleRow retirado = repository.save(VehicleRows.nueva("OPE002", "VAN", null)).block();
        repository.save(VehicleRows.conEstado(retirado, VehicleStatus.DECOMMISSIONED)).block();

        StepVerifier.create(
                        repository.findFiltrados(
                                null, null, null, null, java.time.LocalDate.now(), 10, 0))
                .assertNext(v -> assertThat(v.id()).isEqualTo(activo.id()))
                .verifyComplete();

        StepVerifier.create(
                        repository.countFiltrados(
                                null, null, null, null, java.time.LocalDate.now()))
                .expectNext(1L)
                .verifyComplete();
    }
}
