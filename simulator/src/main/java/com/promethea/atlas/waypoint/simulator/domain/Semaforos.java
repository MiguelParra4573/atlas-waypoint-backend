package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** Los semáforos de un circuito, en orden de marcha. */
class Semaforos {

    private final List<Semaforo> enOrden;
    private final double largoDelCircuito;

    /**
     * En una ruta abierta, que se recorre de ida y vuelta, cada uno aparece en los dos sentidos.
     */
    Semaforos(Ruta ruta, double largoDelCircuito) {
        this.largoDelCircuito = largoDelCircuito;
        this.enOrden =
                ruta.semaforos().stream()
                        .filter(metros -> metros < largoDelCircuito)
                        .flatMap(
                                metros -> {
                                    Duration desfase = desfase(ruta.nombre(), metros);
                                    Stream<Semaforo> ida = Stream.of(new Semaforo(metros, desfase));
                                    return ruta.esCerrada()
                                            ? ida
                                            : Stream.concat(
                                                    ida,
                                                    Stream.of(
                                                            new Semaforo(
                                                                    largoDelCircuito - metros,
                                                                    desfase)));
                                })
                        .sorted(Comparator.comparingDouble(Semaforo::metros))
                        .toList();
    }

    /** El primero que queda por delante; tras el último viene el primero de la vuelta siguiente. */
    @Nullable Semaforo siguiente(double metros) {
        if (enOrden.isEmpty()) {
            return null;
        }
        return enOrden.stream()
                .filter(semaforo -> semaforo.metros() > metros)
                .findFirst()
                .orElse(enOrden.get(0));
    }

    /** Cuántos metros faltan desde ese punto del circuito, siempre hacia adelante. */
    double distancia(double metros, Semaforo semaforo) {
        double falta = semaforo.metros() - metros;
        return falta > 0 ? falta : falta + largoDelCircuito;
    }

    /** Repartido pero fijo: no usa el azar del ruido, así que no cambia la serie de una semilla. */
    private static Duration desfase(String ruta, double metros) {
        int mezcla = (ruta.hashCode() * 31 + Double.hashCode(metros)) * 0x9E3779B9;
        return Duration.ofMillis(Math.floorMod(mezcla, (int) Semaforo.CICLO.toMillis()));
    }
}
