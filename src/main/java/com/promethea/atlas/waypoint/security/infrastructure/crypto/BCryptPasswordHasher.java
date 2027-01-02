package com.promethea.atlas.waypoint.security.infrastructure.crypto;

import com.promethea.atlas.waypoint.security.application.PasswordHasher;
import com.promethea.atlas.waypoint.security.domain.PasswordTooLongException;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class BCryptPasswordHasher implements PasswordHasher {
    private static final int BYTES_MAXIMOS = 72;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public Mono<String> hash(String contrasenaEnClaro) {
        if (contrasenaEnClaro.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS) {
            return Mono.error(new PasswordTooLongException());
        }
        return Mono.fromCallable(() -> encoder.encode(contrasenaEnClaro))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Boolean> coincide(String contrasenaEnClaro, String hash) {
        return Mono.fromCallable(() -> encoder.matches(contrasenaEnClaro, hash))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
