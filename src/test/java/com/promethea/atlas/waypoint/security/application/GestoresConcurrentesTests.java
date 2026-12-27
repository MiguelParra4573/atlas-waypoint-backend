package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.test.StepVerifier;

/**
 * Dos cambios simultáneos, cada uno válido por sí solo, no pueden dejar al sistema sin nadie que
 * gestione usuarios. Contra Postgres y con las transacciones de verdad; se repite para que la
 * carrera tenga ocasión de aparecer.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class GestoresConcurrentesTests {

    private static final int RONDAS = 15;
    private static final List<String> SOLO_MIRAR = List.of("VER_OPERACION");

    @Autowired UserService servicio;
    @Autowired RoleService roles;
    @Autowired AppUserRepository usuarios;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void dosGestoresNoSePuedenDesactivarEntreSi() {
        for (int ronda = 0; ronda < RONDAS; ronda++) {
            limpiador.limpiar();
            UUID una = guardar("una@flota.com", "ADMIN");
            UUID otra = guardar("otra@flota.com", "ADMIN");

            unoGanaYElOtroSeRechaza(servicio.desactivar(una), servicio.desactivar(otra));
        }
    }

    @Test
    void desactivarAUnoMientrasSeCambiaElRolDelOtro() {
        for (int ronda = 0; ronda < RONDAS; ronda++) {
            limpiador.limpiar();
            UUID una = guardar("una@flota.com", "ADMIN");
            UUID otra = guardar("otra@flota.com", "ADMIN");

            unoGanaYElOtroSeRechaza(
                    servicio.desactivar(una), servicio.cambiarRol(otra, una, "SUPERVISOR"));
        }
    }

    @Test
    void quitarleElPermisoAUnRolMientrasSeDesactivaAlOtroGestor() {
        for (int ronda = 0; ronda < RONDAS; ronda++) {
            limpiador.limpiar();
            roles.crear(
                            "JEFATURA",
                            "Jefatura",
                            "Gestiona usuarios",
                            List.of("GESTIONAR_USUARIOS", "VER_OPERACION"))
                    .block();
            UUID admin = guardar("una@flota.com", "ADMIN");
            guardar("otra@flota.com", "JEFATURA");

            unoGanaYElOtroSeRechaza(
                    servicio.desactivar(admin),
                    roles.editar("JEFATURA", "Jefatura", "Solo mira", SOLO_MIRAR));
        }
    }

    /** La tercera no puede entrar: si contara, los otros dos podrían quitarse a la vez. */
    @Test
    void unaTemporalVencidaNoCuentaComoGestorQueQueda() {
        for (int ronda = 0; ronda < RONDAS; ronda++) {
            limpiador.limpiar();
            UUID una = guardar("una@flota.com", "ADMIN");
            UUID otra = guardar("otra@flota.com", "ADMIN");
            UUID vencida = guardarConTemporalVencida("vencida@flota.com", "ADMIN");

            unoGanaYElOtroSeRechaza(servicio.desactivar(una), servicio.desactivar(otra));
            assertThat(Objects.requireNonNull(servicio.desactivar(vencida).block()).active())
                    .as("quitar a quien no puede entrar no resta gestores")
                    .isFalse();
        }
    }

    @Test
    void alCambiarLosPermisosDeUnRolTampocoCuentaLaTemporalVencida() {
        roles.crear(
                        "JEFATURA",
                        "Jefatura",
                        "Gestiona usuarios",
                        List.of("GESTIONAR_USUARIOS", "VER_OPERACION"))
                .block();
        guardar("una@flota.com", "JEFATURA");
        guardarConTemporalVencida("vencida@flota.com", "ADMIN");

        StepVerifier.create(roles.editar("JEFATURA", "Jefatura", "Solo mira", SOLO_MIRAR))
                .expectError(LastUserManagerException.class)
                .verify();
    }

    private UUID guardarConTemporalVencida(String correo, String rol) {
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(
                                        AppUser.alta(
                                                correo,
                                                "Nombre",
                                                null,
                                                null,
                                                null,
                                                "hash",
                                                rol,
                                                OffsetDateTime.now().minusMinutes(1)))
                                .block());
        return Objects.requireNonNull(guardado.id());
    }

    private void unoGanaYElOtroSeRechaza(Mono<?> primero, Mono<?> segundo) {
        List<Signal<Object>> resultados =
                Objects.requireNonNull(
                        Flux.merge(
                                        primero.map(Object.class::cast).materialize(),
                                        segundo.map(Object.class::cast).materialize())
                                .collectList()
                                .block());

        assertThat(resultados).filteredOn(Signal::isOnNext).hasSize(1);
        assertThat(resultados)
                .filteredOn(Signal::isOnError)
                .singleElement()
                .extracting(Signal::getThrowable)
                .isInstanceOf(LastUserManagerException.class);
        assertThat(
                        usuarios.contarActivosConPermiso(
                                        Permission.GESTIONAR_USUARIOS.name(), OffsetDateTime.now())
                                .block())
                .isEqualTo(1L);
    }

    private UUID guardar(String correo, String rol) {
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(correo, "Nombre", "hash", rol)).block());
        return Objects.requireNonNull(guardado.id());
    }
}
