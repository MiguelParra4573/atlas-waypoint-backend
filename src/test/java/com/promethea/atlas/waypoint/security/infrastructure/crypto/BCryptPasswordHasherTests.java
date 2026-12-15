package com.promethea.atlas.waypoint.security.infrastructure.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class BCryptPasswordHasherTests {

    private static final String CLAVE = "clave-secreta";

    private final BCryptPasswordHasher hasher = new BCryptPasswordHasher();

    @Test
    void elHashEsBCryptYNoContieneLaContrasena() {
        StepVerifier.create(hasher.hash(CLAVE))
                .assertNext(
                        hash -> {
                            assertThat(hash).startsWith("$2").doesNotContain(CLAVE);
                            assertThat(new BCryptPasswordEncoder().matches(CLAVE, hash)).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void dosHashesDeLaMismaContrasenaSonDistintos() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        StepVerifier.create(Mono.zip(hasher.hash(CLAVE), hasher.hash(CLAVE)))
                .assertNext(
                        par -> {
                            assertThat(par.getT1()).isNotEqualTo(par.getT2());
                            assertThat(encoder.matches(CLAVE, par.getT1())).isTrue();
                            assertThat(encoder.matches(CLAVE, par.getT2())).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void elCalculoNoOcurreEnElHiloQueLlama() {
        String hiloDeLaPrueba = Thread.currentThread().getName();

        StepVerifier.create(hasher.hash(CLAVE).map(h -> Thread.currentThread().getName()))
                .assertNext(hilo -> assertThat(hilo).isNotEqualTo(hiloDeLaPrueba))
                .verifyComplete();
    }

    @Test
    void coincideSoloConLaContrasenaCorrecta() {
        String hash = hasher.hash(CLAVE).block();

        StepVerifier.create(hasher.coincide(CLAVE, hash)).expectNext(true).verifyComplete();
        StepVerifier.create(hasher.coincide("otra-clave", hash)).expectNext(false).verifyComplete();
    }
}
