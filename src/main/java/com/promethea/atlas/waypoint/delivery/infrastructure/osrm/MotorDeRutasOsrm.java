package com.promethea.atlas.waypoint.delivery.infrastructure.osrm;

import com.promethea.atlas.waypoint.delivery.application.MotorDeRutas;
import com.promethea.atlas.waypoint.delivery.application.MotorDeRutasException;
import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.Exceptions;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.util.retry.Retry;

/**
 * {@link MotorDeRutas} sobre la API HTTP de OSRM. Cada llamada espera lo configurado y se reintenta
 * una vez si no hubo respuesta o fue un 5xx.
 */
@Component
@EnableConfigurationProperties(OsrmProperties.class)
class MotorDeRutasOsrm implements MotorDeRutas {

    private static final Logger LOG = LoggerFactory.getLogger(MotorDeRutasOsrm.class);

    /** El trazo de 50 paradas con sus pasos supera el tope por defecto de 256 KB. */
    private static final int RESPUESTA_MAXIMA_BYTES = 8 * 1024 * 1024;

    private final WebClient cliente;
    private final OsrmProperties propiedades;

    MotorDeRutasOsrm(OsrmProperties propiedades) {
        this.propiedades = propiedades;
        this.cliente =
                WebClient.builder()
                        .baseUrl(propiedades.url())
                        // Sin reutilizar conexiones: OSRM cierra las ociosas a los 5 s y la
                        // siguiente petición caería en una conexión muerta.
                        .clientConnector(new ReactorClientHttpConnector(HttpClient.newConnection()))
                        .codecs(c -> c.defaultCodecs().maxInMemorySize(RESPUESTA_MAXIMA_BYTES))
                        .build();
    }

    @Override
    public Mono<double[][]> tiempos(List<Coordenada> puntos) {
        String ruta =
                "/table/v1/driving/"
                        + coordenadas(puntos)
                        + "?annotations=duration&generate_hints=false";
        return pedir(ruta, Tabla.class, tabla -> matriz(tabla, puntos.size()));
    }

    @Override
    public Mono<List<Tramo>> trazar(List<Coordenada> recorrido) {
        // continue_straight=false: en cada parada el vehículo puede salir por donde le convenga,
        // igual que en la tabla de tiempos con la que se eligió el orden.
        String ruta =
                "/route/v1/driving/"
                        + coordenadas(recorrido)
                        + "?overview=false&steps=true&geometries=geojson&continue_straight=false"
                        + "&generate_hints=false";
        return pedir(ruta, Respuesta.class, r -> tramos(r, recorrido.size()));
    }

    private static String coordenadas(List<Coordenada> puntos) {
        return puntos.stream()
                .map(p -> String.format(Locale.ROOT, "%.6f,%.6f", p.longitud(), p.latitud()))
                .collect(Collectors.joining(";"));
    }

    /**
     * OSRM contesta 200 o 400 con un {@code code}. Todo lo que no sea un resultado o un "no hay
     * camino" termina en {@code MOTOR_NO_DISPONIBLE}.
     */
    private <T extends ConCodigo, R> Mono<R> pedir(
            String ruta, Class<T> tipo, Function<T, R> leer) {
        return cliente.get()
                .uri(ruta)
                .exchangeToMono(
                        respuesta ->
                                respuesta.statusCode().is5xxServerError()
                                        ? respuesta.<T>createError()
                                        : respuesta.bodyToMono(tipo))
                .timeout(propiedades.espera())
                .retryWhen(Retry.max(1).filter(MotorDeRutasOsrm::pasajero))
                .switchIfEmpty(Mono.error(() -> new IllegalStateException("respuesta vacía")))
                .flatMap(
                        cuerpo ->
                                switch (String.valueOf(cuerpo.code())) {
                                    case "Ok" -> Mono.just(cuerpo);
                                    case "NoSegment" -> fallar(Motivo.PUNTO_SIN_CALLE);
                                    case "NoRoute" -> fallar(Motivo.SIN_RUTA);
                                    default ->
                                            Mono.error(
                                                    new IllegalStateException(
                                                            "código " + cuerpo.code()));
                                })
                .map(leer)
                // Después de leer: una respuesta incompleta también es un motor que no sirve.
                .onErrorMap(e -> !(e instanceof MotorDeRutasException), this::noDisponible);
    }

    private static <T> Mono<T> fallar(Motivo motivo) {
        return Mono.error(new MotorDeRutasException(motivo));
    }

    private static boolean pasajero(Throwable e) {
        return e instanceof TimeoutException
                || e instanceof WebClientRequestException
                || (e instanceof WebClientResponseException respuesta
                        && respuesta.getStatusCode().is5xxServerError());
    }

    /** Sin la dirección pedida en el log: lleva las coordenadas de los destinatarios. */
    private MotorDeRutasException noDisponible(Throwable e) {
        Throwable causa = Exceptions.isRetryExhausted(e) && e.getCause() != null ? e.getCause() : e;
        LOG.warn(
                "El motor de rutas en {} no dio una respuesta válida: {}",
                propiedades.url(),
                causa.getClass().getSimpleName());
        return new MotorDeRutasException(Motivo.MOTOR_NO_DISPONIBLE);
    }

    private double[][] matriz(Tabla tabla, int puntos) {
        comprobarCalles(tabla.sources(), puntos);
        exigir(tabla.durations().size() == puntos);
        double[][] tiempos = new double[puntos][puntos];
        // Un hueco es un par sin camino. El que falla es el que no se alcanza desde el centro o no
        // puede volver a él.
        List<Integer> aislados = new ArrayList<>();
        boolean hayHuecos = false;
        for (int i = 0; i < puntos; i++) {
            List<Double> fila = tabla.durations().get(i);
            exigir(fila.size() == puntos);
            for (int j = 0; j < puntos; j++) {
                Double segundos = fila.get(j);
                if (segundos == null) {
                    hayHuecos = true;
                    if (i == 0 || j == 0) {
                        aislados.add(i == 0 ? j : i);
                    }
                } else {
                    tiempos[i][j] = segundos;
                }
            }
        }
        if (hayHuecos) {
            throw new MotorDeRutasException(Motivo.SIN_RUTA, aislados.stream().distinct().toList());
        }
        return tiempos;
    }

    private List<Tramo> tramos(Respuesta respuesta, int puntos) {
        comprobarCalles(respuesta.waypoints(), puntos);
        List<Pierna> piernas = respuesta.routes().get(0).legs();
        exigir(piernas.size() == puntos - 1);
        return piernas.stream().map(MotorDeRutasOsrm::tramo).toList();
    }

    private static Tramo tramo(Pierna pierna) {
        List<List<Double>> trazo =
                pierna.steps().stream()
                        .flatMap(paso -> paso.geometry().coordinates().stream())
                        .toList();
        exigir(!trazo.isEmpty());
        return new Tramo(
                Polilinea.codificar(trazo),
                (int) Math.round(pierna.distance()),
                (int) Math.round(pierna.duration()));
    }

    private void comprobarCalles(List<Enganche> enganches, int puntos) {
        exigir(enganches.size() == puntos);
        List<Integer> lejos =
                IntStream.range(0, puntos)
                        .filter(
                                i ->
                                        enganches.get(i).distance()
                                                > propiedades.distanciaMaximaACalleM())
                        .boxed()
                        .toList();
        if (!lejos.isEmpty()) {
            throw new MotorDeRutasException(Motivo.PUNTO_SIN_CALLE, lejos);
        }
    }

    private static void exigir(boolean formaEsperada) {
        if (!formaEsperada) {
            throw new IllegalStateException("respuesta incompleta");
        }
    }

    private interface ConCodigo {
        String code();
    }

    // Lo que se usa de las respuestas de OSRM, con sus nombres.

    private record Tabla(String code, List<List<Double>> durations, List<Enganche> sources)
            implements ConCodigo {}

    private record Respuesta(String code, List<Itinerario> routes, List<Enganche> waypoints)
            implements ConCodigo {}

    /** Dónde quedó un punto en la red de calles: a {@code distance} metros del pedido. */
    private record Enganche(double distance) {}

    private record Itinerario(List<Pierna> legs) {}

    private record Pierna(double distance, double duration, List<Paso> steps) {}

    private record Paso(Geometria geometry) {}

    private record Geometria(List<List<Double>> coordinates) {}
}
