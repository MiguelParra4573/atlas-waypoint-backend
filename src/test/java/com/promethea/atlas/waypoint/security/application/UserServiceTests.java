package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class UserServiceTests {

    /** El catálogo sembrado por el changeSet 004: solo ADMIN gestiona usuarios. */
    private static final Set<String> ROLES = Set.of("ADMIN", "DESPACHADOR", "SUPERVISOR");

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
        service = new UserService(usuarios, roles, hasher, generador, refreshTokens);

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
        when(usuarios.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(refreshTokens.revocarDelUsuario(any())).thenReturn(Mono.empty());
    }

    @Test
    void crearGuardaElHashYDevuelveLaTemporal() {
        StepVerifier.create(service.crear("Ana@Flota.com", "Ana", "ADMIN"))
                .assertNext(
                        resultado -> {
                            assertThat(resultado.user().passwordHash()).isEqualTo("hash-falso");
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

        StepVerifier.create(service.crear("ana@flota.com", "Ana", "ADMIN"))
                .expectError(DuplicateEmailException.class)
                .verify();

        verify(hasher, never()).hash(any());
        verify(usuarios, never()).guardar(any());
    }

    @Test
    void crearConRolInexistenteFallaSinGuardar() {
        StepVerifier.create(service.crear("ana@flota.com", "Ana", "CHOFER"))
                .expectError(InvalidRoleException.class)
                .verify();

        verify(usuarios, never()).guardar(any());
    }

    @Test
    void cambiarRolDeUsuarioInexistenteFalla() {
        when(usuarios.buscarPorId(any())).thenReturn(Mono.empty());

        StepVerifier.create(service.cambiarRol(id, "SUPERVISOR"))
                .expectError(UserNotFoundException.class)
                .verify();

        verify(usuarios, never()).guardar(any());
    }

    @Test
    void desactivarDosVecesNoVuelveAGuardar() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(usuario().desactivado()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(usuarios, never()).guardar(any());
    }

    @Test
    void reactivarSinContrasenaNuevaNoGeneraTemporal() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(usuario().desactivado()));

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
    }

    @Test
    void desactivarAlUltimoGestorFallaSinGuardar() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS)).thenReturn(Mono.just(1L));

        StepVerifier.create(service.desactivar(id))
                .expectError(LastUserManagerException.class)
                .verify();

        verify(usuarios, never()).guardar(any());
    }

    @Test
    void quitarleElRolAlUltimoGestorFallaSinGuardar() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS)).thenReturn(Mono.just(1L));

        StepVerifier.create(service.cambiarRol(id, "SUPERVISOR"))
                .expectError(LastUserManagerException.class)
                .verify();

        verify(usuarios, never()).guardar(any());
    }

    @Test
    void desactivarUnGestorCuandoHayOtroGuarda() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(admin()));
        when(usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS)).thenReturn(Mono.just(2L));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(usuarios).guardar(any());
    }

    @Test
    void desactivarAQuienNoGestionaNoCuentaGestores() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(usuario()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(usuarios, never()).contarActivosCon(any());
    }

    private static AppUser admin() {
        return AppUser.nuevo("jefa@flota.com", "Jefa", "hash-viejo", "ADMIN");
    }

    private static AppUser usuario() {
        return AppUser.nuevo("ana@flota.com", "Ana", "hash-viejo", "DESPACHADOR");
    }

    @Test
    void desactivarRevocaLasSesiones() {
        when(usuarios.buscarPorId(id)).thenReturn(Mono.just(usuario()));

        StepVerifier.create(service.desactivar(id))
                .assertNext(usuario -> assertThat(usuario.active()).isFalse())
                .verifyComplete();

        verify(refreshTokens).revocarDelUsuario(id);
    }
}
