package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplateNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DuplicateNameException;
import java.time.LocalTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class DeliveryWindowTemplateService {

    private final DeliveryWindowTemplateStore plantillas;

    public DeliveryWindowTemplateService(DeliveryWindowTemplateStore plantillas) {
        this.plantillas = plantillas;
    }

    public Mono<DeliveryWindowTemplate> crear(String name, LocalTime inicio, LocalTime fin) {
        String nombre = name.strip();
        return Mono.fromCallable(() -> DeliveryWindowTemplate.nueva(nombre, inicio, fin))
                .flatMap(
                        plantilla ->
                                nombreLibre(nombre, null)
                                        .then(Mono.defer(() -> plantillas.guardar(plantilla))));
    }

    public Mono<DeliveryWindowTemplate> editar(
            UUID id, String name, LocalTime inicio, LocalTime fin) {
        String nombre = name.strip();
        return existente(id)
                .flatMap(
                        plantilla -> {
                            DeliveryWindowTemplate nueva = plantilla.conDatos(nombre, inicio, fin);
                            return nombreLibre(nombre, id)
                                    .then(Mono.defer(() -> plantillas.guardar(nueva)));
                        });
    }

    /** Dar de baja y reactivar son idempotentes: repetir el mismo valor no cambia nada. */
    public Mono<DeliveryWindowTemplate> cambiarActivo(UUID id, boolean activo) {
        return existente(id)
                .flatMap(
                        plantilla ->
                                plantilla.active() == activo
                                        ? Mono.just(plantilla)
                                        : plantillas.guardar(plantilla.conActivo(activo)));
    }

    public Mono<PagedResult<DeliveryWindowTemplate>> listar(
            @Nullable Boolean activo, PageParams pagina) {
        return ListadoDeCatalogo.pagina(activo, pagina, plantillas::listar, plantillas::contar);
    }

    private Mono<DeliveryWindowTemplate> existente(UUID id) {
        return plantillas
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new DeliveryWindowTemplateNotFoundException(id)));
    }

    private Mono<Void> nombreLibre(String nombre, @Nullable UUID excepto) {
        return plantillas
                .existeNombre(nombre, excepto)
                .flatMap(
                        existe ->
                                existe
                                        ? Mono.<Void>error(
                                                new DuplicateNameException(
                                                        "una plantilla de ventana", nombre))
                                        : Mono.<Void>empty());
    }
}
