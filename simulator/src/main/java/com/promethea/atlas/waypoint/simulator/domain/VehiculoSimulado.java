package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un vehículo de la corrida: lo conduce por su recorrido, aplica el ruido y dice qué publicar. Lo
 * usa un solo hilo.
 *
 * <p>El desorden retiene una lectura y la suelta detrás de la siguiente, más nueva, del mismo
 * vehículo: la clave de Kafka no lo arregla, y es lo que la ingesta tiene que manejar (G-WPT-019).
 */
public class VehiculoSimulado {

    /** Cuánto supera el exceso al límite. */
    static final double FACTOR_EXCESO = 1.3;

    private final UUID vehicleId;
    private final Recorrido recorrido;
    private final GeneradorDeRuido ruido;
    private final Conduccion conduccion;
    private @Nullable Lectura retenida;

    /** {@code salida} es la fracción del circuito ya avanzada al empezar, de 0 a 1. */
    public VehiculoSimulado(
            UUID vehicleId, Ruta ruta, double salida, long semilla, ConfiguracionDeRuido config) {
        this.vehicleId = vehicleId;
        this.recorrido = new Recorrido(ruta, salida);
        this.ruido = new GeneradorDeRuido(semilla, config);
        this.conduccion =
                new Conduccion(
                        recorrido,
                        new Semaforos(ruta, recorrido.largoDelCircuito()),
                        config.limiteKmh() * FACTOR_EXCESO);
    }

    public Paso paso(Instant ahora, Duration transcurrido) {
        RuidoDecidido decidido = ruido.siguiente();
        conduccion.avanzar(
                ahora,
                transcurrido,
                switch (decidido.tipo()) {
                    case EXCESO_DE_VELOCIDAD -> Conduccion.Maniobra.EXCESO;
                    case PARADA -> Conduccion.Maniobra.PARADA;
                    default -> Conduccion.Maniobra.NORMAL;
                });
        PuntoDeRuta punto = recorrido.posicion();
        Lectura nueva =
                new Lectura(
                        vehicleId,
                        ahora,
                        punto.lat(),
                        punto.lon(),
                        unDecimal(conduccion.velocidadKmh()),
                        recorrido.rumbo());

        if (decidido.tipo() == TipoDeRuido.DUPLICADO) {
            return new Paso(decidido, List.of(nueva, nueva), false);
        }
        Lectura anterior = retenida;
        if (decidido.tipo() == TipoDeRuido.DESORDEN && anterior == null) {
            retenida = nueva;
            return new Paso(decidido, List.of(), false);
        }
        if (anterior != null) {
            retenida = null;
            return new Paso(decidido, List.of(nueva, anterior), true);
        }
        return new Paso(decidido, List.of(nueva), false);
    }

    /** La precisión con la que la guarda el backend. */
    private static double unDecimal(double kmh) {
        return Math.round(kmh * 10) / 10.0;
    }

    public long siguienteEspera(long minimoMs, long maximoMs) {
        return ruido.siguienteEspera(minimoMs, maximoMs);
    }
}
