package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.domain.Route;
import com.promethea.atlas.waypoint.telemetry.domain.RoutePoint;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RouteRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired RouteRepository rutas;

    @Autowired RoutePointRepository puntos;

    Route ruta;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        ruta = rutas.save(Route.nueva("Circuito norte")).block();
    }

    private RoutePoint punto(int seq, String lat) {
        return RoutePoint.nuevo(ruta.id(), seq, new BigDecimal(lat), new BigDecimal("-74.080000"));
    }

    @Test
    void devuelveLosVerticesEnElOrdenDelRecorrido() {
        puntos.save(punto(3, "4.730000")).block();
        puntos.save(punto(1, "4.710000")).block();
        puntos.save(punto(2, "4.720000")).block();

        StepVerifier.create(puntos.findByRouteIdOrderBySeq(ruta.id()).map(RoutePoint::seq))
                .expectNext(1, 2, 3)
                .verifyComplete();
    }

    @Test
    void noAdmiteDosVerticesConLaMismaPosicionEnLaRuta() {
        puntos.save(punto(1, "4.710000")).block();

        StepVerifier.create(puntos.save(punto(1, "4.715000")))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void borrarLaRutaArrastraSusVertices() {
        puntos.save(punto(1, "4.710000")).block();
        rutas.deleteById(ruta.id()).block();

        StepVerifier.create(puntos.findByRouteIdOrderBySeq(ruta.id())).verifyComplete();
        assertThat(rutas.findByName("Circuito norte").block()).isNull();
    }
}
