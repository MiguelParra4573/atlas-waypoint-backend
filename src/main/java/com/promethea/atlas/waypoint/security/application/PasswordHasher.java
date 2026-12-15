package com.promethea.atlas.waypoint.security.application;

import reactor.core.publisher.Mono;

public interface PasswordHasher {

    Mono<String> hash(String contrasenaEnClaro);

    Mono<Boolean> coincide(String contrasenaEnClaro, String hash);
}
