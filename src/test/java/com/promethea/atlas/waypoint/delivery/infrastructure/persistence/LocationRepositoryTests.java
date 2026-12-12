package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LocationRepositoryTests {

    @Autowired DatabaseCleaner limpiador;
    @Autowired LocationRepository puntos;
    @Autowired DeliveryRepository entregas;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void rechazaElRadioCero() {
        StepVerifier.create(puntos.save(punto("Sin radio", 0)))
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining("ck_location_radius"))
                .verify();
    }

    @Test
    void sabeSiUnaEntregaUsaElPunto() {
        Location origen = guardado("Bodega norte");
        Location destino = guardado("Cliente sur");
        Location libre = guardado("Punto libre");
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        entregas.save(Delivery.nueva(origen.id(), destino.id(), ahora, ahora.plusHours(2))).block();

        StepVerifier.create(entregas.existsByLocationId(destino.id()))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(entregas.existsByLocationId(libre.id()))
                .expectNext(false)
                .verifyComplete();
    }

    private Location guardado(String nombre) {
        return Objects.requireNonNull(puntos.save(punto(nombre, 100)).block());
    }

    private static Location punto(String nombre, int radio) {
        return Location.nueva(
                nombre, new BigDecimal("4.750000"), new BigDecimal("-74.050000"), radio);
    }
}
