package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateRoleCodeException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.domain.RoleInUseException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/**
 * SQL del catálogo de roles contra Postgres real. Las dos últimas llaman al adaptador directo, sin
 * la pregunta previa del servicio, para simular dos peticiones a la vez.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RoleCatalogStoreAdapterTests {

    private static final Role AUDITOR =
            new Role(
                    "AUDITOR",
                    "Auditor",
                    "Audita",
                    Set.of(Permission.VER_OPERACION, Permission.RECONOCER_ALERTAS));

    @Autowired RoleCatalogStoreAdapter roles;
    @Autowired AppUserRepository usuarios;
    @Autowired DatabaseClient db;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void insertarYBuscarDevuelveElMismoRol() {
        roles.insertar(AUDITOR).block();

        StepVerifier.create(roles.buscarPorCodigo("AUDITOR")).expectNext(AUDITOR).verifyComplete();
        StepVerifier.create(roles.buscarPorCodigo("NADIE")).verifyComplete();
    }

    @Test
    void actualizarReemplazaLosPermisos() {
        roles.insertar(AUDITOR).block();
        Role cambiado = AUDITOR.conCambios("Revisor", "Otra", Set.of(Permission.GESTIONAR_FLOTA));

        roles.actualizar(cambiado).block();

        StepVerifier.create(roles.buscarPorCodigo("AUDITOR")).expectNext(cambiado).verifyComplete();
    }

    @Test
    void guardaFechasYAutorNulo() {
        roles.insertar(AUDITOR).block();
        roles.actualizar(AUDITOR).block();

        Boolean correcto =
                db.sql(
                                """
                                SELECT created_at IS NOT NULL AND updated_at IS NOT NULL
                                       AND created_by IS NULL AND updated_by IS NULL AS correcto
                                FROM role WHERE code = 'AUDITOR'
                                """)
                        .map(fila -> Boolean.TRUE.equals(fila.get("correcto", Boolean.class)))
                        .one()
                        .block();

        assertThat(correcto).isTrue();
    }

    @Test
    void insertarCodigoRepetidoSeTraduce() {
        roles.insertar(AUDITOR).block();

        StepVerifier.create(roles.insertar(AUDITOR))
                .expectError(DuplicateRoleCodeException.class)
                .verify();
    }

    @Test
    void borrarConUsuarioSeTraduce() {
        roles.insertar(AUDITOR).block();
        usuarios.save(AppUser.nuevo("ana@flota.com", "Ana", "hash", "AUDITOR")).block();

        StepVerifier.create(roles.borrar("AUDITOR")).expectError(RoleInUseException.class).verify();
    }
}
