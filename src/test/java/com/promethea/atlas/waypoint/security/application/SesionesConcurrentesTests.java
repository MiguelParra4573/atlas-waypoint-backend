package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidCredentialsException;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.util.function.Tuple2;

/**
 * Operaciones sobre el mismo usuario que se cruzan. La primera se deja sin confirmar un momento,
 * con sus filas bloqueadas, y entonces llega la segunda: así el cruce pasa siempre y no según la
 * suerte.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SesionesConcurrentesTests {

    private static final String CORREO = "ana@flota.com";
    private static final String CLAVE = "Secreta2026xx";
    private static final Duration SIN_CONFIRMAR = Duration.ofMillis(1200);
    private static final Duration LLEGA_LA_SEGUNDA = Duration.ofMillis(500);

    @Autowired AuthService auth;
    @Autowired UserService servicio;
    @Autowired AppUserRepository usuarios;
    @Autowired PasswordHasher hasher;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired TransactionalOperator transaccion;

    private UUID ana;
    private UUID jefa;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        ana = guardar(CORREO, "DESPACHADOR");
        jefa = guardar("jefa@flota.com", "ADMIN");
    }

    @Test
    void unLoginConLaContrasenaViejaNoSobreviveAUnRestablecimiento() {
        var cruce =
                cruzar(
                        servicio.restablecerContrasena(ana, jefa),
                        auth.iniciarSesion(CORREO, CLAVE));

        assertThat(cruce.getT1().isOnNext()).isTrue();
        assertThat(cruce.getT2().getThrowable()).isInstanceOf(InvalidCredentialsException.class);
        assertThat(sesionesVivas()).isZero();
    }

    @Test
    void unLoginNoSobreviveAUnaBaja() {
        var cruce = cruzar(servicio.desactivar(ana), auth.iniciarSesion(CORREO, CLAVE));

        assertThat(cruce.getT1().isOnNext()).isTrue();
        assertThat(cruce.getT2().getThrowable()).isInstanceOf(InvalidCredentialsException.class);
        assertThat(sesionesVivas()).isZero();
    }

    private <A, B> Tuple2<Signal<A>, Signal<B>> cruzar(Mono<A> primera, Mono<B> segunda) {
        Mono<A> abierta =
                transaccion.transactional(
                        primera.flatMap(valor -> Mono.delay(SIN_CONFIRMAR).thenReturn(valor)));
        return Objects.requireNonNull(
                Mono.zip(
                                abierta.materialize(),
                                Mono.delay(LLEGA_LA_SEGUNDA).then(segunda).materialize())
                        .block());
    }

    private long sesionesVivas() {
        return Objects.requireNonNull(
                db.sql(
                                "SELECT count(*) AS n FROM refresh_token WHERE user_id = :id AND"
                                        + " used_at IS NULL AND revoked_at IS NULL")
                        .bind("id", ana)
                        .map(fila -> Objects.requireNonNull(fila.get("n", Long.class)))
                        .one()
                        .block());
    }

    private UUID guardar(String correo, String rol) {
        String hash = Objects.requireNonNull(hasher.hash(CLAVE).block());
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(correo, "Nombre", hash, rol)).block());
        return Objects.requireNonNull(guardado.id());
    }
}
