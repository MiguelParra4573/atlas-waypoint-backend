package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DeliveryWindowTemplateStore;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.DuplicateNameException;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DeliveryWindowTemplateStoreAdapter implements DeliveryWindowTemplateStore {

    private final DeliveryWindowTemplateRepository plantillas;

    public DeliveryWindowTemplateStoreAdapter(DeliveryWindowTemplateRepository plantillas) {
        this.plantillas = plantillas;
    }

    @Override
    public Mono<DeliveryWindowTemplate> guardar(DeliveryWindowTemplate plantilla) {
        // Si dos altas con el mismo nombre se cruzan, la restricción única decide.
        return plantillas
                .save(plantilla)
                .onErrorMap(
                        ex ->
                                ex instanceof DataIntegrityViolationException
                                        && String.valueOf(ex.getMessage())
                                                .contains("uq_delivery_window_template_name"),
                        ex ->
                                new DuplicateNameException(
                                        "una plantilla de ventana", plantilla.name()));
    }

    @Override
    public Mono<DeliveryWindowTemplate> buscarPorId(UUID id) {
        return plantillas.findById(id);
    }

    @Override
    public Flux<DeliveryWindowTemplate> listar(@Nullable Boolean activo, PageParams pagina) {
        return plantillas.findPagina(activo, pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable Boolean activo) {
        return plantillas.contarPorActivo(activo);
    }

    @Override
    public Mono<Boolean> existeNombre(String nombre, @Nullable UUID excepto) {
        return plantillas.existeNombre(nombre, excepto);
    }
}
