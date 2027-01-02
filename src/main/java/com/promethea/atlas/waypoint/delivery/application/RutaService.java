package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta;
import com.promethea.atlas.waypoint.delivery.domain.OrdenDeParadas;
import com.promethea.atlas.waypoint.delivery.domain.OrdenSugerido;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import com.promethea.atlas.waypoint.delivery.domain.Trazado;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Orden sugerido y trazo por las calles de una jornada (P23). Nunca falla porque falle el motor de
 * rutas: el resultado lo dice y quien llama conserva el orden que tenía.
 */
@Service
public class RutaService {

    private final MotorDeRutas motor;

    public RutaService(MotorDeRutas motor) {
        this.motor = motor;
    }

    /** Con menos de dos paradas no hay nada que ordenar y no se consulta al motor. */
    public Mono<OrdenSugerido> sugerirOrden(Coordenada centro, List<Coordenada> paradas) {
        List<Integer> recibido = IntStream.range(0, paradas.size()).boxed().toList();
        if (paradas.size() < 2) {
            return Mono.just(new OrdenSugerido(recibido, null));
        }
        List<Coordenada> puntos = new ArrayList<>();
        puntos.add(centro);
        puntos.addAll(paradas);
        return motor.tiempos(puntos)
                // El cálculo es de procesador: fuera del hilo que atiende la red.
                .publishOn(Schedulers.parallel())
                .map(tiempos -> new OrdenSugerido(OrdenDeParadas.sugerir(tiempos), null))
                .onErrorResume(
                        MotorDeRutasException.class,
                        e -> Mono.just(new OrdenSugerido(recibido, fallo(e, paradas.size()))));
    }

    /** El trazo de las paradas en el orden en que llegan, con el regreso al centro. */
    public Mono<Trazado> trazar(Coordenada centro, List<Coordenada> paradasEnOrden) {
        if (paradasEnOrden.isEmpty()) {
            return Mono.just(new Trazado(List.of(), null, null));
        }
        List<Coordenada> recorrido = new ArrayList<>();
        recorrido.add(centro);
        recorrido.addAll(paradasEnOrden);
        recorrido.add(centro);
        int paradas = paradasEnOrden.size();
        return motor.trazar(recorrido)
                .map(
                        tramos -> {
                            List<Tramo> aParadas = List.copyOf(tramos.subList(0, paradas));
                            return new Trazado(aParadas, tramos.get(paradas), null);
                        })
                .onErrorResume(
                        MotorDeRutasException.class,
                        e -> Mono.just(Trazado.sinTrazo(fallo(e, paradas))));
    }

    /** El motor cuenta el centro en la posición 0 y, en el trazo, también al final. */
    private static FalloDeRuta fallo(MotorDeRutasException e, int paradas) {
        boolean centro = e.puntos().stream().anyMatch(p -> p == 0 || p > paradas);
        List<Integer> fallidas =
                e.puntos().stream().filter(p -> p > 0 && p <= paradas).map(p -> p - 1).toList();
        return new FalloDeRuta(e.motivo(), centro, fallidas);
    }
}
