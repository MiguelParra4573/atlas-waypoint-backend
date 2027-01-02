package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DeliveryStore;
import com.promethea.atlas.waypoint.delivery.application.FiltroDeEntregas;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DeliveryStoreAdapter implements DeliveryStore {

    private final DeliveryRepository entregas;

    private final ListadoDeEntregas listado;

    DeliveryStoreAdapter(DeliveryRepository entregas, ListadoDeEntregas listado) {
        this.entregas = entregas;
        this.listado = listado;
    }

    @Override
    public Mono<Delivery> guardar(Delivery delivery) {
        return entregas.save(delivery);
    }

    @Override
    public Mono<Delivery> buscarPorId(UUID id) {
        return entregas.findById(id);
    }

    @Override
    public Flux<Delivery> listar(FiltroDeEntregas filtro, PageParams pagina) {
        return listado.pagina(filtro, pagina);
    }

    @Override
    public Mono<Long> contar(FiltroDeEntregas filtro) {
        return listado.contar(filtro);
    }

    @Override
    public Flux<Delivery> pendientes(PageParams pagina) {
        return entregas.findSinAsignar(pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contarPendientes() {
        return entregas.contarSinAsignar();
    }

    @Override
    public Flux<Delivery> delVehiculo(UUID vehicleId) {
        return entregas.findByVehicleIdAndPackageCodeIsNull(vehicleId);
    }

    @Override
    public Flux<Delivery> activasDelVehiculo(UUID vehicleId) {
        return entregas.findActivasPorVehiculo(vehicleId);
    }

    @Override
    public Mono<Boolean> tieneEnCurso(UUID vehicleId) {
        return entregas.existeEnCurso(vehicleId);
    }

    @Override
    public Mono<Boolean> registrarLlegadaAlOrigen(
            UUID deliveryId, UUID vehicleId, OffsetDateTime llegada) {
        return entregas.anotarLlegadaAlOrigen(deliveryId, vehicleId, llegada)
                .map(filas -> filas > 0);
    }

    @Override
    public Mono<Boolean> transicionar(Delivery nueva, Set<DeliveryStatus> previos) {
        FailureReason motivo = nueva.failureReason();
        return entregas.actualizarEstadoSiEstaba(
                        Objects.requireNonNull(nueva.id()),
                        nueva.status().name(),
                        motivo == null ? null : motivo.name(),
                        nueva.actualDepartureAt(),
                        nueva.actualArrivalAt(),
                        previos.stream().map(DeliveryStatus::name).toList())
                .map(filas -> filas > 0);
    }

    @Override
    public Flux<Delivery> vencidasSinEntregar(OffsetDateTime momento) {
        return entregas.findVencidasSinEntregar(momento);
    }
}
