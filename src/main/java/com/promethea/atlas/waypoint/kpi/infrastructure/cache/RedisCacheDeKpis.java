package com.promethea.atlas.waypoint.kpi.infrastructure.cache;

import com.promethea.atlas.waypoint.kpi.application.CacheDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.Kpis;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import java.time.Duration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/** Guarda los {@link Kpis} como JSON en Redis con vencimiento: Redis borra la clave solo. */
@Component
public class RedisCacheDeKpis implements CacheDeKpis {

    private final ReactiveStringRedisTemplate redis;
    private final JsonMapper json;

    public RedisCacheDeKpis(ReactiveStringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    /**
     * Un rango, una clave: cambiar el rango obliga a recalcular todos. La versión cambia con la
     * forma de {@link Kpis}, para no leer lo que guardó un despliegue anterior.
     */
    static String clave(RangoDeKpis rango) {
        return "kpis:v2:" + rango.desde() + ":" + rango.hasta();
    }

    @Override
    public Mono<Kpis> leer(RangoDeKpis rango) {
        return redis.opsForValue()
                .get(clave(rango))
                .map(texto -> json.readValue(texto, Kpis.class));
    }

    @Override
    public Mono<Void> guardar(Kpis kpis, Duration vigencia) {
        return Mono.fromCallable(() -> json.writeValueAsString(kpis))
                .flatMap(texto -> redis.opsForValue().set(clave(kpis.rango()), texto, vigencia))
                .then();
    }
}
