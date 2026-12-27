package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.security.domain.DuplicateRoleCodeException;
import com.promethea.atlas.waypoint.security.domain.InvalidRoleDefinitionException;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.domain.RoleInUseException;
import com.promethea.atlas.waypoint.security.domain.RoleNotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Caminos de {@link RoleService} con los puertos simulados. Que un error deshaga lo guardado no se
 * puede comprobar aquí, porque no hay transacción: lo demuestra {@code RoleControllerTests}.
 */
class RoleServiceTests {

    private static final Role AUDITOR =
            new Role("AUDITOR", "Auditor", "Audita", Set.of(Permission.VER_OPERACION));
    private static final Role GESTOR =
            new Role(
                    "GESTOR",
                    "Gestor",
                    "Gestiona",
                    Set.of(Permission.VER_OPERACION, Permission.GESTIONAR_USUARIOS));

    private RoleCatalogStore roles;
    private UserStore usuarios;
    private RoleService service;

    @BeforeEach
    void setUp() {
        roles = mock(RoleCatalogStore.class);
        usuarios = mock(UserStore.class);
        when(usuarios.bloquearGestionDeUsuarios()).thenReturn(Mono.empty());
        service = new RoleService(roles, usuarios, Clock.systemUTC());

        when(roles.buscarPorCodigo(any())).thenReturn(Mono.empty());
        when(roles.insertar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(roles.actualizar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void crearGuardaElRolConSusPermisos() {
        StepVerifier.create(service.crear("AUDITOR", "Auditor", "Audita", List.of("VER_OPERACION")))
                .expectNext(AUDITOR)
                .verifyComplete();

        verify(roles).insertar(AUDITOR);
    }

    @Test
    void crearConCodigoRepetidoFallaSinInsertar() {
        when(roles.buscarPorCodigo("AUDITOR")).thenReturn(Mono.just(AUDITOR));

        StepVerifier.create(service.crear("AUDITOR", "Auditor", "Otra", List.of("GESTIONAR_FLOTA")))
                .expectError(DuplicateRoleCodeException.class)
                .verify();

        verify(roles, never()).insertar(any());
    }

    @Test
    void crearConPermisoInexistenteFallaComoMono() {
        StepVerifier.create(service.crear("AUDITOR", "Auditor", "Audita", List.of("VOLAR")))
                .expectError(InvalidRoleDefinitionException.class)
                .verify();

        verify(roles, never()).insertar(any());
    }

    @Test
    void editarRolInexistenteFalla() {
        StepVerifier.create(service.editar("NADIE", "Nadie", "Otra", List.of("VER_OPERACION")))
                .expectError(RoleNotFoundException.class)
                .verify();

        verify(roles, never()).actualizar(any());
    }

    @Test
    void editarSinPerderLaGestionNoCuentaGestores() {
        when(roles.buscarPorCodigo("AUDITOR")).thenReturn(Mono.just(AUDITOR));

        StepVerifier.create(
                        service.editar("AUDITOR", "Auditor", "Otra", List.of("GESTIONAR_FLOTA")))
                .expectNext(
                        new Role("AUDITOR", "Auditor", "Otra", Set.of(Permission.GESTIONAR_FLOTA)))
                .verifyComplete();

        verify(usuarios, never()).contarActivosCon(any(), any());
    }

    @Test
    void quitarLaGestionAlUltimoRolFalla() {
        when(roles.buscarPorCodigo("GESTOR")).thenReturn(Mono.just(GESTOR));
        when(usuarios.contarActivosCon(eq(Permission.GESTIONAR_USUARIOS), any()))
                .thenReturn(Mono.just(0L));

        StepVerifier.create(
                        service.editar("GESTOR", "Gestor", "Gestiona", List.of("VER_OPERACION")))
                .expectError(LastUserManagerException.class)
                .verify();
    }

    @Test
    void quitarLaGestionSiQuedaOtroGestorPasa() {
        when(roles.buscarPorCodigo("GESTOR")).thenReturn(Mono.just(GESTOR));
        when(usuarios.contarActivosCon(eq(Permission.GESTIONAR_USUARIOS), any()))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(
                        service.editar("GESTOR", "Gestor", "Gestiona", List.of("VER_OPERACION")))
                .assertNext(rol -> assertThat(rol.puede(Permission.GESTIONAR_USUARIOS)).isFalse())
                .verifyComplete();
    }

    @Test
    void borrarRolEnUsoFallaSinBorrar() {
        when(roles.buscarPorCodigo("AUDITOR")).thenReturn(Mono.just(AUDITOR));
        when(roles.tieneUsuarios("AUDITOR")).thenReturn(Mono.just(true));

        StepVerifier.create(service.borrar("AUDITOR"))
                .expectError(RoleInUseException.class)
                .verify();

        verify(roles, never()).borrar(any());
    }

    @Test
    void borrarRolLibreTerminaVacio() {
        when(roles.buscarPorCodigo("AUDITOR")).thenReturn(Mono.just(AUDITOR));
        when(roles.tieneUsuarios("AUDITOR")).thenReturn(Mono.just(false));
        when(roles.borrar("AUDITOR")).thenReturn(Mono.empty());

        StepVerifier.create(service.borrar("AUDITOR")).verifyComplete();

        verify(roles).borrar("AUDITOR");
    }
}
