package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.OrigenDeSesion;
import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.test.StepVerifier;

/**
 * SQL de los refresh tokens contra Postgres real. {@code DatabaseCleaner} no nombra la tabla {@code
 * refresh_token}: la vacía el {@code CASCADE} que sigue su clave foránea a {@code app_user}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RefreshTokenStoreAdapterTests {

    private static final OffsetDateTime VENCE =
            OffsetDateTime.of(2030, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);

    @Autowired RefreshTokenStoreAdapter refreshTokens;
    @Autowired AppUserRepository usuarios;
    @Autowired DatabaseCleaner limpiador;

    private static final OrigenDeSesion ORIGEN = new OrigenDeSesion("10.0.0.7", "Firefox");

    private UUID ana;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        ana = guardarUsuario("ana@flota.com");
    }

    @Test
    void guardarYBuscarPorHuella() {
        RefreshToken guardado =
                guardar(RefreshToken.deSesionNueva(ana, "huella-uno", VENCE, ORIGEN));

        assertThat(guardado.id()).isNotNull();
        StepVerifier.create(refreshTokens.buscarPorHuella("huella-uno"))
                .assertNext(
                        encontrado -> {
                            assertThat(encontrado.id()).isEqualTo(guardado.id());
                            assertThat(encontrado.userId()).isEqualTo(ana);
                            assertThat(encontrado.familyId()).isEqualTo(guardado.familyId());
                            assertThat(encontrado.expiresAt().toInstant())
                                    .isEqualTo(VENCE.toInstant());
                            assertThat(encontrado.usedAt()).isNull();
                            assertThat(encontrado.revokedAt()).isNull();
                        })
                .verifyComplete();
        StepVerifier.create(refreshTokens.buscarPorHuella("otra-huella")).verifyComplete();
    }

    @Test
    void marcarUsadoSoloFuncionaUnaVez() {
        UUID id = idDe(guardar(RefreshToken.deSesionNueva(ana, "huella-uno", VENCE, ORIGEN)));

        StepVerifier.create(refreshTokens.marcarUsado(id)).expectNext(true).verifyComplete();
        StepVerifier.create(refreshTokens.marcarUsado(id)).expectNext(false).verifyComplete();
        assertThat(buscar("huella-uno").usedAt()).isNotNull();
    }

    @Test
    void revocarFamiliaNoTocaLasOtras() {
        RefreshToken primera =
                guardar(RefreshToken.deSesionNueva(ana, "huella-uno", VENCE, ORIGEN));
        guardar(primera.siguiente("huella-uno-b", VENCE));
        guardar(RefreshToken.deSesionNueva(ana, "huella-dos", VENCE, ORIGEN));

        StepVerifier.create(refreshTokens.revocarFamilia(primera.familyId())).verifyComplete();

        assertThat(buscar("huella-uno").revokedAt()).isNotNull();
        assertThat(buscar("huella-uno-b").revokedAt()).isNotNull();
        assertThat(buscar("huella-dos").revokedAt()).isNull();
    }

    @Test
    void revocarDelUsuarioCierraTodasSusSesiones() {
        UUID beto = guardarUsuario("beto@flota.com");
        guardar(RefreshToken.deSesionNueva(ana, "huella-uno", VENCE, ORIGEN));
        guardar(RefreshToken.deSesionNueva(ana, "huella-dos", VENCE, ORIGEN));
        guardar(RefreshToken.deSesionNueva(beto, "huella-beto", VENCE, ORIGEN));

        StepVerifier.create(refreshTokens.revocarDelUsuario(ana)).verifyComplete();

        assertThat(buscar("huella-uno").revokedAt()).isNotNull();
        assertThat(buscar("huella-dos").revokedAt()).isNotNull();
        assertThat(buscar("huella-beto").revokedAt()).isNull();
    }

    @Test
    void vigentesTraeUnaPorSesionAbiertaConLasFechasDeSuFamilia() {
        RefreshToken primera =
                guardar(RefreshToken.deSesionNueva(ana, "huella-uno", VENCE, ORIGEN));
        refreshTokens.marcarUsado(idDe(primera)).block();
        RefreshToken renovada = guardar(primera.siguiente("huella-uno-b", VENCE));
        RefreshToken cerrada =
                guardar(RefreshToken.deSesionNueva(ana, "huella-dos", VENCE, ORIGEN));
        refreshTokens.revocarFamilia(cerrada.familyId()).block();
        guardar(RefreshToken.deSesionNueva(ana, "huella-vencida", VENCE.minusYears(10), ORIGEN));

        StepVerifier.create(refreshTokens.vigentesDe(ana, VENCE.minusDays(1)))
                .assertNext(
                        sesion -> {
                            assertThat(sesion.id()).isEqualTo(primera.familyId());
                            assertThat(sesion.startedAt())
                                    .isBefore(sesion.lastActivityAt())
                                    .isCloseTo(primera.createdAt(), within(1, ChronoUnit.MILLIS));
                            assertThat(sesion.lastActivityAt())
                                    .isCloseTo(renovada.createdAt(), within(1, ChronoUnit.MILLIS));
                            assertThat(sesion.ip()).isEqualTo("10.0.0.7");
                            assertThat(sesion.userAgent()).isEqualTo("Firefox");
                        })
                .verifyComplete();
    }

    private UUID guardarUsuario(String email) {
        AppUser usuario =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(email, "Nombre", "hash", "ADMIN")).block());
        return Objects.requireNonNull(usuario.id());
    }

    private RefreshToken guardar(RefreshToken token) {
        return Objects.requireNonNull(refreshTokens.guardar(token).block());
    }

    private RefreshToken buscar(String huella) {
        return Objects.requireNonNull(refreshTokens.buscarPorHuella(huella).block());
    }

    private static UUID idDe(RefreshToken token) {
        return Objects.requireNonNull(token.id());
    }
}
