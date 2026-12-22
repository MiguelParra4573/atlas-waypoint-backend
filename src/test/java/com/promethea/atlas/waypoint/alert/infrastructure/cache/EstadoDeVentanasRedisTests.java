package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

/**
 * El estado de ventanas contra un Redis real: sobrevive a un adaptador nuevo sobre el mismo Redis.
 */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest
class EstadoDeVentanasRedisTests {

    @Autowired ReactiveStringRedisTemplate redis;

    EstadoDeVentanasRedis estado;
    UUID vehicleId;

    @BeforeEach
    void preparar() {
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
        estado = new EstadoDeVentanasRedis(redis);
        vehicleId = UUID.randomUUID();
    }

    @Test
    void sumarExcesoCuentaLecturasSeguidas() {
        assertThat(estado.sumarExceso(vehicleId).block()).isEqualTo(1L);
        assertThat(estado.sumarExceso(vehicleId).block()).isEqualTo(2L);
        assertThat(estado.sumarExceso(vehicleId).block()).isEqualTo(3L);
    }

    @Test
    void inicioDeParadaConservaLaPrimeraMarca() {
        OffsetDateTime primera = OffsetDateTime.parse("2026-12-15T10:00:00Z");

        assertThat(estado.inicioDeParada(vehicleId, primera).block()).isEqualTo(primera);
        assertThat(estado.inicioDeParada(vehicleId, primera.plusMinutes(5)).block())
                .isEqualTo(primera);
    }

    @Test
    void reiniciarBorraLaVentana() {
        estado.sumarExceso(vehicleId).block();
        estado.sumarExceso(vehicleId).block();

        estado.reiniciar(vehicleId, AlertType.SPEEDING).block();

        assertThat(estado.sumarExceso(vehicleId).block()).isEqualTo(1L);
    }

    @Test
    void reiniciarLaParadaBorraLaMarca() {
        OffsetDateTime primera = OffsetDateTime.parse("2026-12-15T10:00:00Z");
        estado.inicioDeParada(vehicleId, primera).block();

        estado.reiniciar(vehicleId, AlertType.LONG_STOP).block();

        OffsetDateTime nueva = primera.plusMinutes(30);
        assertThat(estado.inicioDeParada(vehicleId, nueva).block()).isEqualTo(nueva);
    }

    @Test
    void laVentanaSobreviveAUnaInstanciaNueva() {
        estado.sumarExceso(vehicleId).block();
        estado.sumarExceso(vehicleId).block();

        var despuesDelReinicio = new EstadoDeVentanasRedis(redis);

        assertThat(despuesDelReinicio.sumarExceso(vehicleId).block()).isEqualTo(3L);
    }
}
