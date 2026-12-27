package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidCredentialsException;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import com.promethea.atlas.waypoint.security.domain.OrigenDeSesion;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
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
    private static final OrigenDeSesion ORIGEN = new OrigenDeSesion("10.0.0.7", "Firefox");
    private static final Duration SIN_CONFIRMAR = Duration.ofMillis(1200);
    private static final Duration LLEGA_LA_SEGUNDA = Duration.ofMillis(500);

    @Autowired AuthService auth;
    @Autowired UserSessionService sesiones;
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
                        auth.iniciarSesion(CORREO, CLAVE, ORIGEN));

        assertThat(cruce.getT1().isOnNext()).isTrue();
        assertThat(cruce.getT2().getThrowable()).isInstanceOf(InvalidCredentialsException.class);
        assertThat(sesionesVivas()).isZero();
    }

    @Test
    void unLoginNoSobreviveAUnaBaja() {
        var cruce = cruzar(servicio.desactivar(ana), auth.iniciarSesion(CORREO, CLAVE, ORIGEN));

        assertThat(cruce.getT1().isOnNext()).isTrue();
        assertThat(cruce.getT2().getThrowable()).isInstanceOf(InvalidCredentialsException.class);
        assertThat(sesionesVivas()).isZero();
    }

    /**
     * La renovación ya marcó el token viejo e insertó el nuevo, que el cierre todavía no ve: sin
     * bloquear antes al usuario, el nuevo quedaría vivo.
     */
    @Test
    void unaRenovacionEnCursoNoDejaVivaLaSesionQueSeCierra() {
        String token = entrar();

        var cruce = cruzar(auth.refrescarSesion(token), sesiones.cerrar(ana, familia()));

        assertThat(cruce.getT1().isOnNext()).isTrue();
        assertThat(cruce.getT2().isOnComplete()).isTrue();
        assertThat(sesionesVivas()).isZero();
    }

    @Test
    void unaRenovacionEnCursoTampocoSobreviveAlRestoDeCierres() {
        List<Supplier<Mono<?>>> cierres =
                List.of(
                        () -> sesiones.cerrarTodas(ana),
                        () -> servicio.restablecerContrasena(ana, jefa),
                        () -> servicio.desactivar(ana),
                        () -> auth.cambiarContrasena(ana, CLAVE, "OtraClave2026x"));
        for (Supplier<Mono<?>> cierre : cierres) {
            prepararBase();
            String token = entrar();

            var cruce = cruzar(auth.refrescarSesion(token), cierre.get());

            assertThat(cruce.getT2().getThrowable()).isNull();
            assertThat(sesionesVivas()).isZero();
        }
    }

    @Test
    void unaRenovacionQueLlegaMientrasSeCierraYaNoPasa() {
        String token = entrar();

        var cruce = cruzar(sesiones.cerrar(ana, familia()), auth.refrescarSesion(token));

        assertThat(cruce.getT2().getThrowable()).isInstanceOf(InvalidSessionException.class);
        assertThat(sesionesVivas()).isZero();
    }

    @Test
    void cerrarSesionPropiaConUnaRenovacionEnCursoNoLaDejaViva() {
        String token = entrar();

        var cruce = cruzar(auth.refrescarSesion(token), auth.cerrarSesion(token));

        assertThat(cruce.getT2().isOnComplete()).isTrue();
        assertThat(sesionesVivas()).isZero();
    }

    @Test
    void editarEIniciarSesionALaVezNoSePisan() {
        for (boolean primeroLaEdicion : new boolean[] {true, false}) {
            prepararBase();
            Mono<?> edicion = servicio.editar(ana, jefa, datos(), "DESPACHADOR");
            Mono<?> entrada = auth.iniciarSesion(CORREO, CLAVE, ORIGEN);

            var cruce = primeroLaEdicion ? cruzar(edicion, entrada) : cruzar(entrada, edicion);

            assertThat(cruce.getT1().isOnNext()).isTrue();
            assertThat(cruce.getT2().isOnNext()).isTrue();
            AppUser guardado = Objects.requireNonNull(usuarios.findById(ana).block());
            assertThat(guardado.fullName()).isEqualTo("Ana Editada");
            assertThat(guardado.phone()).isEqualTo("0991234567");
            assertThat(guardado.lastLoginAt()).isNotNull();
        }
    }

    @Test
    void editarYCambiarLaContrasenaALaVezNoSePisan() {
        var cruce =
                cruzar(
                        auth.cambiarContrasena(ana, CLAVE, "OtraClave2026x"),
                        servicio.editar(ana, jefa, datos(), "DESPACHADOR"));

        assertThat(cruce.getT2().isOnNext()).isTrue();
        AppUser guardado = Objects.requireNonNull(usuarios.findById(ana).block());
        assertThat(guardado.fullName()).isEqualTo("Ana Editada");
        assertThat(hasher.coincide("OtraClave2026x", guardado.passwordHash()).block()).isTrue();
    }

    private String entrar() {
        return Objects.requireNonNull(auth.iniciarSesion(CORREO, CLAVE, ORIGEN).block())
                .refreshToken();
    }

    private UUID familia() {
        return Objects.requireNonNull(sesiones.listar(ana).blockFirst()).id();
    }

    private static DatosDeUsuario datos() {
        return new DatosDeUsuario(CORREO, "Ana Editada", "0991234567", null, null);
    }

    private Tuple2<Signal<Object>, Signal<Object>> cruzar(Mono<?> primera, Mono<?> segunda) {
        // El valor por defecto es para las operaciones que no devuelven nada.
        Mono<Object> abierta =
                transaccion.transactional(
                        primera.map(Object.class::cast)
                                .defaultIfEmpty("hecho")
                                .delayElement(SIN_CONFIRMAR));
        return Objects.requireNonNull(
                Mono.zip(
                                abierta.materialize(),
                                Mono.delay(LLEGA_LA_SEGUNDA)
                                        .then(segunda.map(Object.class::cast))
                                        .materialize())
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
