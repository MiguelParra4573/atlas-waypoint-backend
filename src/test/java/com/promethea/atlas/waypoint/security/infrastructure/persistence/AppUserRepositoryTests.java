package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/**
 * El esquema protege el usuario aunque alguien se salte la API: correo único, rol de la lista
 * cerrada y FK de auditoría hacia {@code app_user} (G-WPT-013).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AppUserRepositoryTests {

    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseClient db;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void rechazaElCorreoRepetido() {
        usuarios.save(usuario("ana@flota.com")).block();

        StepVerifier.create(usuarios.save(usuario("ana@flota.com")))
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining("uk_app_user_email"))
                .verify();
    }

    @Test
    void rechazaUnRolQueNoEstaEnElCatalogo() {
        StepVerifier.create(
                        db.sql(
                                        "INSERT INTO app_user (email, full_name, password_hash,"
                                            + " role) VALUES ('chofer@flota.com', 'Chofer', 'x',"
                                            + " 'CHOFER')")
                                .then())
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining("fk_app_user_role"))
                .verify();
    }

    @Test
    void laAuditoriaApuntaAUnUsuarioExistente() {
        VehicleRow vehiculo =
                Objects.requireNonNull(
                        vehiculos.save(VehicleRows.nueva("USR001", "VAN", 1000)).block());

        StepVerifier.create(
                        db.sql("UPDATE vehicle SET created_by = :u WHERE id = :v")
                                .bind("u", UUID.randomUUID())
                                .bind("v", Objects.requireNonNull(vehiculo.id()))
                                .then())
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining("fk_vehicle_created_by"))
                .verify();
    }

    @Test
    void cuentaSoloLosActivosConElPermiso() {
        usuarios.save(usuario("activa@flota.com")).block();
        usuarios.save(usuario("inactiva@flota.com"))
                .flatMap(u -> usuarios.actualizarEstado(Objects.requireNonNull(u.id()), false))
                .block();
        usuarios.save(AppUser.nuevo("sup@flota.com", "Sup", "hash-falso", "SUPERVISOR")).block();

        StepVerifier.create(
                        usuarios.contarActivosConPermiso(
                                "GESTIONAR_USUARIOS", OffsetDateTime.now()))
                .expectNext(1L)
                .verifyComplete();
        StepVerifier.create(usuarios.contarActivosConPermiso("VER_OPERACION", OffsetDateTime.now()))
                .expectNext(2L)
                .verifyComplete();
    }

    private static AppUser usuario(String email) {
        return AppUser.nuevo(email, "Ana", "hash-falso", "ADMIN");
    }
}
