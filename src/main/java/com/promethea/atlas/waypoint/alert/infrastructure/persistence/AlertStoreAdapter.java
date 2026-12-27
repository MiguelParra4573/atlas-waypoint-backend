package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.AlertStore;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link AlertStore} sobre {@link AlertRepository}. La {@code DuplicateKeyException}
 * del índice único parcial sale tal cual: el caso de uso la atrapa.
 */
@Component
public class AlertStoreAdapter implements AlertStore {

    private final AlertRepository repositorio;

    public AlertStoreAdapter(AlertRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type) {
        return repositorio.findAbierta(vehicleId, type);
    }

    @Override
    public Flux<Alert> abiertasDeRegla(UUID vehicleId) {
        return repositorio.findAbiertasDeRegla(vehicleId);
    }

    @Override
    public Mono<Void> refrescar(UUID id, OffsetDateTime momento) {
        return repositorio.refrescar(id, momento).then();
    }

    @Override
    public Mono<Void> refrescarSubiendoMedida(
            UUID id, OffsetDateTime momento, double medida, double limite) {
        return repositorio.refrescarSubiendoMedida(id, momento, medida, limite).then();
    }

    @Override
    public Flux<Alert> resolverDeVehiculo(UUID vehicleId, OffsetDateTime momento) {
        return repositorio.resolverDeVehiculo(vehicleId, momento);
    }

    @Override
    public Mono<Alert> resolverSiAbierta(UUID id, OffsetDateTime momento) {
        return repositorio.resolverSiAbierta(id, momento);
    }

    @Override
    public Mono<Alert> guardar(Alert alerta) {
        return repositorio.save(alerta);
    }

    @Override
    public Mono<Alert> buscar(UUID id) {
        return repositorio.findById(id);
    }

    @Override
    public Mono<Boolean> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento) {
        return repositorio.reconocerSiActiva(id, usuario, momento).map(filas -> filas == 1);
    }

    @Override
    public Flux<Alert> reconocerActivas(
            Collection<UUID> ids, UUID usuario, OffsetDateTime momento) {
        return repositorio.reconocerActivas(ids, usuario, momento);
    }

    @Override
    public Flux<Alert> abiertas(PageParams pagina) {
        return repositorio.findAbiertas(pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contarAbiertas() {
        return repositorio.contarAbiertas();
    }

    @Override
    public Flux<Alert> historialDe(UUID vehicleId) {
        return repositorio.findByVehicleIdOrderByTriggeredAtDesc(vehicleId);
    }

    @Override
    public Flux<Alert> abiertasDeTipo(AlertType type) {
        return repositorio.findAbiertasDeTipo(type);
    }

    @Override
    public Flux<Alert> abiertasDeEntrega(UUID deliveryId) {
        return repositorio.findAbiertasDeEntrega(deliveryId);
    }
}
