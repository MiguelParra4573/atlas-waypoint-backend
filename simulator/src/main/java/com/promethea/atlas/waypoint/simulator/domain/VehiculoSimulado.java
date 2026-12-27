package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un vehículo de la corrida: mueve su recorrido, aplica el ruido y dice qué publicar. Lo usa un
 * solo hilo.
 *
 * <p>El desorden retiene una lectura y la suelta detrás de la siguiente, más nueva, del mismo
 * vehículo: la clave de Kafka no lo arregla, y es lo que la ingesta tiene que manejar (G-WPT-019).
 */
public class VehiculoSimulado {

    /** La velocidad sin ruido. */
    static final double CRUCERO_KMH = 50;

    /** Cuánto supera el exceso al límite. */
    static final double FACTOR_EXCESO = 1.3;

    private final UUID vehicleId;
    private final Recorrido recorrido;
    private final GeneradorDeRuido ruido;
    private final ConfiguracionDeRuido config;
    private @Nullable Lectura retenida;

    /** {@code salida} es la fracción del circuito ya avanzada al empezar, de 0 a 1. */
    public VehiculoSimulado(
            UUID vehicleId, Ruta ruta, double salida, long semilla, ConfiguracionDeRuido config) {
        this.vehicleId = vehicleId;
        this.recorrido = new Recorrido(ruta, salida);
        this.ruido = new GeneradorDeRuido(semilla, config);
        this.config = config;
    }

    public Paso paso(Instant ahora, Duration transcurrido) {
        RuidoDecidido decidido = ruido.siguiente();
        double velocidad =
                switch (decidido.tipo()) {
                    case EXCESO_DE_VELOCIDAD -> config.limiteKmh() * FACTOR_EXCESO;
                    case PARADA -> 0;
                    default -> CRUCERO_KMH;
                };
        recorrido.avanzar(velocidad / 3.6 * transcurrido.toMillis() / 1000);
        PuntoDeRuta punto = recorrido.posicion();
        Lectura nueva =
                new Lectura(
                        vehicleId, ahora, punto.lat(), punto.lon(), velocidad, recorrido.rumbo());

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

    public long siguienteEspera(long minimoMs, long maximoMs) {
        return ruido.siguienteEspera(minimoMs, maximoMs);
    }
}
