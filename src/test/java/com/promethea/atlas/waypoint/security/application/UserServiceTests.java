package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateEmailException;
import com.promethea.atlas.waypoint.security.domain.InvalidRoleException;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.UserNotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class UserServiceTests {

    /** El catálogo sembrado por el changeSet 004: solo ADMIN gestiona usuarios. */
    private static final Set<String> ROLES = Set.of("ADMIN", "DESPACHADOR", "SUPERVISOR");

    private static final Instant AHORA = Instant.parse("2026-12-27T10:00:00Z");

    private final UUID id = UUID.randomUUID();

    private UserStore usuarios;
    private RoleStore roles;
    private PasswordHasher hasher;
    private TemporaryPasswordGenerator generador;
    private RefreshTokenStore refreshTokens;
    private UserService service;

    @BeforeEach
    void setUp() {
        usuarios = mock(UserStore.class);
        hasher = mock(PasswordHasher.class);
        generador = mock(TemporaryPasswordGenerator.class);
        roles = mock(RoleStore.class);
        refreshTokens = mock(RefreshTokenStore.class);
        SecurityProperties propiedades =
                new SecurityProperties(
                        "secreto-solo-para-pruebas-de-32-caracteres-o-mas",
                        Duration.ofMinutes(15),
                        Duration.ofDays(7),
                        Duration.ofHours(72),
                        true,
                        "http://localhost:15373",
                        List.of("127.0.0.1/32"));
        RecuperacionDeAcceso recuperacion = mock(RecuperacionDeAcceso.class);
        when(recuperacion.invitar(any())).thenReturn(Mono.just(false));
        service =
                new UserService(
                        usuarios,
                        roles,
                        hasher,
                        generador,
                        refreshTokens,
                        propiedades,
                        Clock.fixed(AHORA, ZoneOffset.UTC),
                        sinTransaccion(),
                        recuperacion);

        when(roles.existe(any()))
                .thenAnswer(inv -> Mono.just(ROLES.contains(inv.<String>getArgument(0))));
        when(roles.tienePermiso(any(), any()))
                .thenAnswer(
                        inv ->
                                Mono.just(
                                        "ADMIN".equals(inv.getArgument(0))
                                                || inv.getArgument(1) == Permission.VER_OPERACION));

        when(generador.generar()).thenReturn("temporal-fija");
        when(hasher.hash(any())).thenReturn(Mono.just("hash-falso"));
        when(usuarios.existeEmail(any())).thenReturn(Mono.just(false));
        when(usuarios.insertar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(refreshTokens.revocarDelUsuario(any())).thenReturn(Mono.empty());
        when(usuarios.bloquearGestionDeUsuarios()).thenReturn(Mono.empty());
        when(usuarios.actualizarRol(any(), any())).thenReturn(Mono.empty());
        when(usuarios.actualizarEstado(any(), anyBoolean())).thenReturn(Mono.empty());
        when(usuarios.actualizarContrasena(any(), any(), anyBoolean(), any()))
                .thenReturn(Mono.empty());
        when(usuarios.buscarPorId(any())).thenReturn(Mono.just(inactivo()));
    }

    @Test
    void crearGuardaElHashYDevuelveLaTemporal() {
        StepVerifier.create(service.crear(datos("Ana@Flota.com"), "ADMIN"))
                .assertNext(
                        resultado -> {
                            assertThat(resultado.user().passwordHash()).isEqualTo("hash-falso");
                            assertThat(resultado.user().temporaryPasswordExpiresAt())
                                    .isEqualTo(
                                            AHORA.plus(Duration.ofHours(72))
                                                    .atOffset(ZoneOffset.UTC));
                            assertThat(resultado.user().email()).isEqualTo("ana@flota.com");
                            assertThat(resultado.user().role()).isEqualTo("ADMIN");
                            assertThat(resultado.temporaryPassword()).isEqualTo("temporal-fija");
                        })
                .verifyComplete();

        verify(hasher).hash("temporal-fija");
        verify(usuarios).existeEmail("ana@flota.com");
    }

    @Test
    void crearConCorreoRepetidoFallaSinCalcularElHash() {
        when(usuarios.existeEmail(any())).thenReturn(Mono.just(true));

        StepVerifier.create(service.crear(datos("ana@flota.com"), "ADMIN"))
                .expectError(DuplicateEmailException.class)
                .verify();

        verify(hasher, never()).hash(any());
        noSeEscribio();
    }

    @Test
    void crearConRolInexistenteFallaSinGuardar() {
        StepVerifier.create(service.crear(datos("ana@flota.com"), "CHOFER"))
                .expectError(InvalidRoleException.class)
                .verify();

        noSeEscribio();
    }

    @Test
    void cambiarRolDeUsuarioInexistenteFalla() {
        when(usuarios.buscarPorIdBloqueando(any())).thenReturn(Mono.empty());

        StepVerifier.create(service.cambiarRol(id, UUID.randomUUID(), "SUPERVISOR"))
                .expectError(UserNotFoundException.class)
                .verify();

        noSeEscribio();
    }

    @Test
    void desactivarDosVecesNoVuelveAGuardar() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(inactivo()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        noSeEscribio();
    }

    @Test
    void reactivarSinContrasenaNuevaNoGeneraTemporal() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(inactivo()));
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(usuario()));

        StepVerifier.create(service.reactivar(id, false))
                .assertNext(
                        resultado -> {
                            assertThat(resultado.user().active()).isTrue();
                            assertThat(resultado.user().passwordHash()).isEqualTo("hash-viejo");
                            assertThat(resultado.temporaryPassword()).isNull();
                        })
                .verifyComplete();

        verify(generador, never()).generar();
        verify(hasher, never()).hash(any());
        verify(usuarios).actualizarEstado(id, true);
        verify(usuarios, never()).actualizarContrasena(any(), any(), anyBoolean(), any());
    }

    @Test
    void desactivarAlUltimoGestorFallaSinGuardar() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(eq(Permission.GESTIONAR_USUARIOS), any()))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(service.desactivar(id))
                .expectError(LastUserManagerException.class)
                .verify();

        noSeEscribio();
    }

    @Test
    void quitarleElRolAlUltimoGestorFallaSinGuardar() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(eq(Permission.GESTIONAR_USUARIOS), any()))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(service.cambiarRol(id, UUID.randomUUID(), "SUPERVISOR"))
                .expectError(LastUserManagerException.class)
                .verify();

        noSeEscribio();
    }

    @Test
    void desactivarUnGestorCuandoHayOtroGuarda() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(eq(Permission.GESTIONAR_USUARIOS), any()))
                .thenReturn(Mono.just(2L));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(usuarios).actualizarEstado(id, false);
    }

    @Test
    void desactivarAQuienNoGestionaNoCuentaGestores() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(usuarios, never()).contarActivosCon(any(), any());
    }

    /** Aquí no hay base: el operador deja pasar lo que recibe. */
    private static TransactionalOperator sinTransaccion() {
        TransactionalOperator operador = mock(TransactionalOperator.class);
        when(operador.transactional(ArgumentMatchers.<Mono<Object>>any()))
                .thenAnswer(inv -> inv.getArgument(0));
        return operador;
    }

    private static DatosDeUsuario datos(String correo) {
        return new DatosDeUsuario(correo, "Ana", null, null, null);
    }

    private static AppUser inactivo() {
        return new AppUser(
                null,
                "ana@flota.com",
                "Ana",
                "hash-viejo",
                "DESPACHADOR",
                false,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private void noSeEscribio() {
        verify(usuarios, never()).insertar(any());
        verify(usuarios, never()).actualizarRol(any(), any());
        verify(usuarios, never()).actualizarEstado(any(), anyBoolean());
        verify(usuarios, never()).actualizarContrasena(any(), any(), anyBoolean(), any());
    }

    private static AppUser admin() {
        return AppUser.nuevo("jefa@flota.com", "Jefa", "hash-viejo", "ADMIN");
    }

    private static AppUser usuario() {
        return AppUser.nuevo("ana@flota.com", "Ana", "hash-viejo", "DESPACHADOR");
    }

    @Test
    void desactivarRevocaLasSesiones() {
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(refreshTokens).revocarDelUsuario(id);
    }
}
