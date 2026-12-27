package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.validacion.Imeis;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * La última señal y el último rechazo de cada GPS. Lo más reciente vive en memoria, que es lo que
 * se consulta; en la base se guarda una copia para que sobreviva a un reinicio, como mucho una vez
 * cada {@link #INTERVALO} por equipo y enseguida cuando cambia de estado (de aceptado a un motivo
 * de rechazo, o al revés). Así no hay una escritura por posición. Un reinicio puede perder como
 * mucho ese intervalo.
 *
 * <p>Anotar nunca hace esperar ni fallar a quien anota: la escritura va por su cuenta y un error
 * solo queda en el log.
 *
 * <p>Solo se llama con IMEI registrados, así que la memoria no crece con lo que mande un extraño.
 */
@Service
public class SenalesDeDispositivos {

    static final Duration INTERVALO = Duration.ofSeconds(30);
    private static final Duration ESPERA_DE_LA_BASE = Duration.ofSeconds(5);
    private static final Logger LOG = LoggerFactory.getLogger(SenalesDeDispositivos.class);

    private final SenalStore almacen;
    private final Clock reloj;
    private final Map<String, EstadoDeConexion> memoria = new ConcurrentHashMap<>();
    private final Map<String, Escritura> escrituras = new ConcurrentHashMap<>();
    private final Map<String, Instant> escriturasPorToken = new ConcurrentHashMap<>();

    /**
     * La última escritura de un equipo.
     *
     * @param motivo nulo si lo escrito fue una lectura aceptada
     */
    private record Escritura(@Nullable MotivoDeRechazo motivo, Instant en) {}

    public SenalesDeDispositivos(SenalStore almacen, Clock reloj) {
        this.almacen = almacen;
        this.reloj = reloj;
    }

    public void aceptada(String imei, FuenteDeSenal fuente, LecturaAceptada lectura) {
        Instant ahora = ahora();
        var senal = new SenalDeDispositivo(ahora, fuente, lectura);
        recordar(imei, new EstadoDeConexion(senal, null));
        if (cambioOVencido(imei, null, ahora)) {
            guardar(imei, () -> almacen.guardarSenal(imei, senal));
        }
    }

    /**
     * Un token inválido lo puede mandar cualquiera: no cuenta como cambio de estado del equipo y se
     * guarda como mucho una vez por intervalo.
     */
    public void rechazada(String imei, MotivoDeRechazo motivo) {
        Instant ahora = ahora();
        var rechazo = new RechazoDeDispositivo(ahora, motivo);
        recordar(imei, new EstadoDeConexion(null, rechazo));
        boolean toca =
                motivo == MotivoDeRechazo.TOKEN_INVALIDO
                        ? vencidoPorToken(imei, ahora)
                        : cambioOVencido(imei, motivo, ahora);
        if (toca) {
            guardar(imei, () -> almacen.guardarRechazo(imei, rechazo));
        }
    }

    public Mono<EstadoDeConexion> deUno(String imei) {
        return deVarios(List.of(imei))
                .map(estados -> estados.getOrDefault(imei, EstadoDeConexion.SIN_DATOS));
    }

    /**
     * Lo guardado, puesto al día con lo que hay en memoria. Si la base falla, responde con la
     * memoria. Los IMEI sin datos no salen.
     */
    public Mono<Map<String, EstadoDeConexion>> deVarios(Collection<String> imeis) {
        if (imeis.isEmpty()) {
            return Mono.just(Map.of());
        }
        return Mono.defer(() -> almacen.buscar(imeis))
                .timeout(ESPERA_DE_LA_BASE)
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo leer la última señal de los GPS", error);
                            return Mono.just(Map.of());
                        })
                .defaultIfEmpty(Map.of())
                .map(guardados -> alDia(imeis, guardados));
    }

    /**
     * Vacía lo que está en memoria; lo guardado no se toca. Equivale a lo que pierde un reinicio.
     */
    public void olvidar() {
        memoria.clear();
        escrituras.clear();
        escriturasPorToken.clear();
    }

    private Map<String, EstadoDeConexion> alDia(
            Collection<String> imeis, Map<String, EstadoDeConexion> guardados) {
        Map<String, EstadoDeConexion> todos = new HashMap<>(guardados);
        for (String imei : imeis) {
            EstadoDeConexion reciente = memoria.get(imei);
            if (reciente != null) {
                todos.merge(imei, reciente, EstadoDeConexion::combinar);
            }
        }
        return todos;
    }

    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private void recordar(String imei, EstadoDeConexion estado) {
        memoria.merge(imei, estado, EstadoDeConexion::combinar);
    }

    private boolean cambioOVencido(String imei, @Nullable MotivoDeRechazo motivo, Instant ahora) {
        var toca = new AtomicBoolean();
        escrituras.compute(
                imei,
                (clave, previa) -> {
                    if (previa != null
                            && previa.motivo() == motivo
                            && !vencido(previa.en(), ahora)) {
                        return previa;
                    }
                    toca.set(true);
                    return new Escritura(motivo, ahora);
                });
        return toca.get();
    }

    private boolean vencidoPorToken(String imei, Instant ahora) {
        var toca = new AtomicBoolean();
        escriturasPorToken.compute(
                imei,
                (clave, previa) -> {
                    if (previa != null && !vencido(previa, ahora)) {
                        return previa;
                    }
                    toca.set(true);
                    return ahora;
                });
        return toca.get();
    }

    private static boolean vencido(Instant escrito, Instant ahora) {
        return !ahora.isBefore(escrito.plus(INTERVALO));
    }

    private void guardar(String imei, Supplier<Mono<Void>> escritura) {
        Mono.defer(escritura)
                .timeout(ESPERA_DE_LA_BASE)
                .doOnError(
                        error ->
                                LOG.warn(
                                        "No se pudo guardar la conexión del GPS {}",
                                        Imeis.enmascarar(imei),
                                        error))
                .onErrorComplete()
                .subscribe();
    }
}
