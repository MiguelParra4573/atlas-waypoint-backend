package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateDocumentException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

@Service
public class DriverService {

    private final DriverStore driverStore;

    private final DriverAssignmentStore asignaciones;
    private final Clock reloj;

    public DriverService(DriverStore driverStore, DriverAssignmentStore asignaciones, Clock reloj) {
        this.driverStore = driverStore;
        this.asignaciones = asignaciones;
        this.reloj = reloj;
    }

    public Mono<Driver> crear(String fullName, @Nullable String document) {
        return Mono.defer(
                () -> {
                    if (document != null) {
                        return driverStore
                                .existeDocumento(document)
                                .flatMap(
                                        existe -> {
                                            if (existe) {
                                                return Mono.error(
                                                        () ->
                                                                new DuplicateDocumentException(
                                                                        document));
                                            } else {
                                                Driver conductor = Driver.nuevo(fullName, document);
                                                return driverStore.guardar(conductor);
                                            }
                                        });
                    } else {
                        Driver conductor = Driver.nuevo(fullName, null);
                        return driverStore.guardar(conductor);
                    }
                });
    }

    /** Cambia nombre y documento. El documento solo choca con el de otro conductor. */
    public Mono<Driver> editar(UUID id, String fullName, @Nullable String document) {
        return buscar(id)
                .flatMap(
                        existente -> {
                            Driver editado = existente.editado(fullName, document);
                            if (document == null) {
                                return driverStore.guardar(editado);
                            }
                            return driverStore
                                    .existeDocumentoDeOtro(document, id)
                                    .flatMap(
                                            repetido ->
                                                    repetido
                                                            ? Mono.<Driver>error(
                                                                    () ->
                                                                            new DuplicateDocumentException(
                                                                                    document))
                                                            : driverStore.guardar(editado));
                        });
    }

    /**
     * Da de baja al conductor y cierra su asignación vigente, si la tiene, para que el vehículo
     * quede libre. Es idempotente: desactivar uno ya inactivo lo devuelve igual.
     */
    @Transactional
    public Mono<Driver> desactivar(UUID id) {
        return buscar(id)
                .flatMap(
                        conductor -> {
                            if (!conductor.active()) {
                                return Mono.just(conductor);
                            }
                            return asignaciones
                                    .vigenteDelConductor(id)
                                    .flatMap(
                                            vigente ->
                                                    asignaciones.guardar(
                                                            vigente.cerrada(
                                                                    OffsetDateTime.now(reloj))))
                                    .then(
                                            Mono.defer(
                                                    () ->
                                                            driverStore.guardar(
                                                                    conductor.conActividad(
                                                                            false))));
                        });
    }

    /** Idempotente: reactivar uno ya activo lo devuelve igual. No restablece asignaciones. */
    public Mono<Driver> reactivar(UUID id) {
        return buscar(id)
                .flatMap(
                        conductor ->
                                conductor.active()
                                        ? Mono.just(conductor)
                                        : driverStore.guardar(conductor.conActividad(true)));
    }

    private Mono<Driver> buscar(UUID id) {
        return driverStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new DriverNotFoundException(id)));
    }

    public Mono<PagedResult<Driver>> listar(PageParams pagina, @Nullable Boolean active) {
        return Mono.zip(
                driverStore.listar(pagina, active).collectList(),
                driverStore.contar(active),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }
}
