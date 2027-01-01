package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.Duration;
import reactor.core.publisher.Mono;

/** Puerto de salida de los correos de acceso. Fallan con error si el servidor no los acepta. */
public interface CorreoDeAcceso {

    Mono<Void> restablecer(AppUser usuario, String enlace, Duration vigencia);

    Mono<Void> invitar(AppUser usuario, String enlace, Duration vigencia);

    Mono<Void> avisarCambio(AppUser usuario);
}
