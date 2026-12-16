package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class IngestaDeTelemetria {

    private final FlotaConocida flota;
    private final HistorialDePosiciones historial;

    public IngestaDeTelemetria(FlotaConocida flota, HistorialDePosiciones historial) {
        this.flota = flota;
        this.historial = historial;
    }

    public Mono<ResultadoDeIngesta> ingerir(Position position) {
        return flota.existe(position.vehicleId())
                .filter(existe -> existe)
                .switchIfEmpty(
                        Mono.error(() -> new VehiculoDesconocidoException(position.vehicleId())))
                .flatMap(existe -> historial.guardar(position))
                .map(nueva -> nueva ? ResultadoDeIngesta.ACEPTADA : ResultadoDeIngesta.DUPLICADA);
    }

    /*
    ESQUELETO · cambios de P11 en la ingesta   (G-WPT-019)
    Campos    Agrega UltimasPosiciones cache y EventosDeFlota eventos, `private final`, al
              constructor.
    Hace      En ingerir, cuando historial.guardar devuelve true (posición nueva):
              1. cache.guardarSiEsMasNueva(UltimaPosicion.desde(position)).
              2. Si devuelve true, eventos.publicar(EventoDeFlota.nuevo(POSICION, vehicleId,
                 datos)), con datos: ts, lat, lon y, si no son nulos, speedKmh y headingDeg.
              3. Devuelve ACEPTADA, también si era más vieja: está en el histórico. Una más vieja
                 no llega a Redis, ni al stream, ni a las reglas de P14.
    Operadores
      .flatMap(nueva -> nueva ? alDia(position).thenReturn(ACEPTADA) : Mono.just(DUPLICADA))
          alDia es un método privado con los pasos 1 y 2, que devuelve Mono<Void>.
      .doOnNext(masNueva -> ...)
          Hace algo con cada valor sin cambiarlo: aquí, publicar si es true.
    Ojo       Map.of no acepta nulos: arma datos con un HashMap y agrega solo lo que no es null.
              IngestaDeTelemetriaTests crea el servicio con dos argumentos: se ajusta al escribir
              las pruebas de P11.
    Terminaste StreamDeFlotaTests y FleetStreamControllerTests pasan. Al terminar, borra este
               comentario.
    */
}
