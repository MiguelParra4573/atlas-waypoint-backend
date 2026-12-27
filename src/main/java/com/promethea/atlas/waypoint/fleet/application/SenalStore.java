package com.promethea.atlas.waypoint.fleet.application;

import java.util.Collection;
import java.util.Map;
import reactor.core.publisher.Mono;

/** Puerto: lo que sobrevive a un reinicio de la última señal y el último rechazo de cada GPS. */
public interface SenalStore {

    /** Reemplaza la señal guardada del IMEI, salvo que la guardada sea posterior. */
    Mono<Void> guardarSenal(String imei, SenalDeDispositivo senal);

    /** Reemplaza el rechazo guardado del IMEI, salvo que el guardado sea posterior. */
    Mono<Void> guardarRechazo(String imei, RechazoDeDispositivo rechazo);

    /** Por IMEI; los que no tienen nada guardado no salen. */
    Mono<Map<String, EstadoDeConexion>> buscar(Collection<String> imeis);
}
