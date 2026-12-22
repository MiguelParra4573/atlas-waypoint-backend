package com.promethea.atlas.waypoint.delivery.infrastructure.fleet;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.test.StepVerifier;

/** El UPDATE condicional del estado del vehículo (G-WPT-016): solo cambia IDLE y ACTIVE. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EstadoDelVehiculoAdapterTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired VehicleRepository vehiculos;

    @Autowired EstadoDelVehiculoAdapter adaptador;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    @Test
    void activaYLiberaElVehiculo() {
        UUID id = guardar("EST001", VehicleStatus.IDLE);

        StepVerifier.create(adaptador.activarSiLibre(id)).expectNext(true).verifyComplete();
        assertThat(estado(id)).isEqualTo(VehicleStatus.ACTIVE);

        StepVerifier.create(adaptador.activarSiLibre(id)).expectNext(false).verifyComplete();

        StepVerifier.create(adaptador.liberarSiActivo(id)).expectNext(true).verifyComplete();
        assertThat(estado(id)).isEqualTo(VehicleStatus.IDLE);
    }

    @Test
    void noTocaMantenimientoNiRetirado() {
        UUID mantenimiento = guardar("EST002", VehicleStatus.MAINTENANCE);
        UUID retirado = guardar("EST003", VehicleStatus.DECOMMISSIONED);

        for (UUID id : new UUID[] {mantenimiento, retirado}) {
            StepVerifier.create(adaptador.activarSiLibre(id)).expectNext(false).verifyComplete();
            StepVerifier.create(adaptador.liberarSiActivo(id)).expectNext(false).verifyComplete();
        }
        assertThat(estado(mantenimiento)).isEqualTo(VehicleStatus.MAINTENANCE);
        assertThat(estado(retirado)).isEqualTo(VehicleStatus.DECOMMISSIONED);
    }

    private UUID guardar(String placa, VehicleStatus estado) {
        VehicleRow base = vehiculos.save(VehicleRows.nueva(placa, "TRUCK", 5000)).block();
        return vehiculos.save(VehicleRows.conEstado(base, estado)).block().id();
    }

    private VehicleStatus estado(UUID id) {
        return vehiculos.findById(id).block().status();
    }
}
