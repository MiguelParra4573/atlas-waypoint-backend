package com.promethea.atlas.waypoint.kpi.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que los KPIs 2 y 3 necesitan de una fila de {@code position}. No es {@code Position} de
 * telemetry: un módulo no importa el dominio de otro.
 *
 * @param speedKmh nulo si el dispositivo no la mandó
 */
public record MuestraDePosicion(
        UUID vehicleId, OffsetDateTime ts, double lat, double lon, @Nullable Double speedKmh) {

    /*
    ESQUELETO · MuestraDePosicion
    Qué es     Record de dominio. Ya están los componentes.
    Orden      1 detenida.
    Terminaste TiempoDetenidoTests pasa entera. Al terminar, borra este comentario.

    1 · detenida
    Firma     public boolean detenida()
    Devuelve  true si speedKmh no es nulo y es menor que 1. Sin velocidad, no se sabe: false.
    Igual a   Position.detenido(), en telemetry: el mismo umbral de 1 km/h.
    */
}
