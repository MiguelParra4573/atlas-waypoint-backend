package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de T01, etapa 5: lo que llega de {@code alerts.events} y {@code deliveries.events}
 * sale al stream SSE como evento {@code alert} o {@code delivery}. Al de alerta se le agrega la
 * placa, que el módulo de alertas no conoce; si el vehículo no está en el catálogo, o la búsqueda
 * falla, la placa va nula y el evento sale igual.
 */
@Service
public class EmpujeDeCambios {

    private static final String CAMPO_VEHICLE_ID = "vehicleId";
    private static final String CAMPO_PLACA = "plate";

    private final EventosDeFlota eventos;
    private final IdentidadesDeVehiculos identidades;

    public EmpujeDeCambios(EventosDeFlota eventos, IdentidadesDeVehiculos identidades) {
        this.eventos = eventos;
        this.identidades = identidades;
    }

    /**
     * Publica el evento {@code alert}. {@code datos} trae los campos del contrato sin la placa; el
     * resultado la lleva justo después de {@code vehicleId}.
     */
    public Mono<Void> alerta(UUID vehicleId, Map<String, Object> datos) {
        return placaDe(vehicleId)
                .doOnNext(
                        placa ->
                                eventos.publicar(
                                        EventoDeFlota.nuevo(
                                                TipoDeEventoDeFlota.ALERTA,
                                                vehicleId,
                                                conPlaca(datos, placa.orElse(null)))))
                .then();
    }

    /** Publica el evento {@code delivery}, con los campos tal como llegan. */
    public Mono<Void> entrega(UUID vehicleId, Map<String, Object> datos) {
        return Mono.fromRunnable(
                () ->
                        eventos.publicar(
                                EventoDeFlota.nuevo(
                                        TipoDeEventoDeFlota.ENTREGA, vehicleId, datos)));
    }

    private Mono<Optional<String>> placaDe(UUID vehicleId) {
        return identidades
                .todas()
                .filter(identidad -> identidad.vehicleId().equals(vehicleId))
                .next()
                .map(identidad -> Optional.of(identidad.plate()))
                .onErrorResume(error -> Mono.empty())
                .defaultIfEmpty(Optional.empty());
    }

    private static Map<String, Object> conPlaca(Map<String, Object> datos, @Nullable String placa) {
        Map<String, Object> resultado = new LinkedHashMap<>();
        datos.forEach(
                (campo, valor) -> {
                    resultado.put(campo, valor);
                    if (CAMPO_VEHICLE_ID.equals(campo)) {
                        resultado.put(CAMPO_PLACA, placa);
                    }
                });
        return resultado;
    }
}
