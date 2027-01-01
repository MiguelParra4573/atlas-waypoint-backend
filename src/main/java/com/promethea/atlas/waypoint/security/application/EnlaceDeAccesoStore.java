package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.EnlaceDeAcceso;
import java.time.OffsetDateTime;
import reactor.core.publisher.Mono;

/** Puerto de salida de los enlaces de acceso. Cada usuario tiene como mucho uno. */
public interface EnlaceDeAccesoStore {

    /**
     * Guarda el enlace en lugar del anterior, salvo que el anterior se haya emitido después de
     * {@code limite}.
     *
     * @return si se guardó
     */
    Mono<Boolean> reemplazar(EnlaceDeAcceso enlace, OffsetDateTime limite);

    Mono<EnlaceDeAcceso> buscarPorHuella(String tokenHash);
}
