package com.promethea.atlas.waypoint.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(properties = "waypoint.rate-limit.activo=true")
class LimitadorDeTasaTests {

    @Autowired LimitadorDeTasa limitador;
    @Autowired ReactiveStringRedisTemplate redis;

    @Test
    void permiteHastaElTopeYLuegoFallaConElTiempoRestante() {
        String clave = "prueba:" + UUID.randomUUID();

        StepVerifier.create(limitador.exigir(clave, 2)).verifyComplete();
        StepVerifier.create(limitador.exigir(clave, 2)).verifyComplete();
        StepVerifier.create(limitador.exigir(clave, 2))
                .expectErrorSatisfies(
                        e -> {
                            assertThat(e).isInstanceOf(RateLimitedException.class);
                            Duration espera = ((RateLimitedException) e).reintentarEn();
                            assertThat(espera.toSeconds()).isBetween(1L, 60L);
                        })
                .verify();
    }

    @Test
    void cadaClaveCuentaPorSeparado() {
        String a = "prueba:" + UUID.randomUUID();
        String b = "prueba:" + UUID.randomUUID();

        StepVerifier.create(limitador.exigir(a, 1)).verifyComplete();
        StepVerifier.create(limitador.exigir(b, 1)).verifyComplete();
    }

    @Test
    void laClaveVenceConLaVentana() {
        String clave = "prueba:" + UUID.randomUUID();
        limitador.exigir(clave, 5).block();

        Long ttl = redis.getExpire("ratelimit:" + clave).map(Duration::toMillis).block();

        assertThat(ttl).isNotNull().isPositive().isLessThanOrEqualTo(60_000L);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void siRedisFallaDejaPasar() {
        ReactiveStringRedisTemplate caido = mock(ReactiveStringRedisTemplate.class);
        when(caido.execute(any(RedisScript.class), any(List.class), any(List.class)))
                .thenReturn(Flux.error(new IllegalStateException("Redis caído")));
        var propiedades =
                new RateLimitProperties(true, Duration.ofMinutes(1), 1, 1, 1, 1, 1, List.of());
        var conRedisCaido = new LimitadorDeTasa(caido, propiedades);

        assertThatCode(() -> conRedisCaido.exigir("x", 1).block()).doesNotThrowAnyException();
    }

    @Test
    void apagadoNoTocaRedis() {
        ReactiveStringRedisTemplate redisMock = mock(ReactiveStringRedisTemplate.class);
        var propiedades =
                new RateLimitProperties(false, Duration.ofMinutes(1), 1, 1, 1, 1, 1, List.of());

        StepVerifier.create(new LimitadorDeTasa(redisMock, propiedades).exigir("x", 0))
                .verifyComplete();
    }
}
