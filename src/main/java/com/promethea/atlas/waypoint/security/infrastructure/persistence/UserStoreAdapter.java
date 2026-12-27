package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.application.DatosDeUsuario;
import com.promethea.atlas.waypoint.security.application.UserFilter;
import com.promethea.atlas.waypoint.security.application.UserStore;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateDocumentException;
import com.promethea.atlas.waypoint.security.domain.DuplicateEmailException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class UserStoreAdapter implements UserStore {
    private final AppUserRepository appUserRepository;

    public UserStoreAdapter(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Override
    public Mono<AppUser> insertar(AppUser usuario) {
        return appUserRepository
                .save(usuario)
                .onErrorMap(DuplicateKeyException.class, e -> repetido(e, usuario.email()));
    }

    @Override
    public Mono<Void> actualizarDatos(UUID id, DatosDeUsuario datos, String rol) {
        return appUserRepository
                .actualizarDatos(
                        id,
                        datos.email(),
                        datos.fullName(),
                        datos.phone(),
                        datos.jobTitle(),
                        datos.document(),
                        rol)
                .onErrorMap(DuplicateKeyException.class, e -> repetido(e, datos.email()))
                .then();
    }

    /** Cada índice único tiene su mensaje; se distinguen por el nombre de la restricción. */
    private static Throwable repetido(DuplicateKeyException error, String email) {
        String causa = String.valueOf(error.getMostSpecificCause().getMessage());
        if (causa.contains("uk_app_user_document")) {
            return new DuplicateDocumentException();
        }
        if (causa.contains("uk_app_user_email")) {
            return new DuplicateEmailException(email);
        }
        return error;
    }

    @Override
    public Mono<AppUser> buscarPorIdBloqueando(UUID id) {
        return appUserRepository.findByIdBloqueando(id);
    }

    @Override
    public Mono<Void> bloquearGestionDeUsuarios() {
        return appUserRepository.bloquearGestionDeUsuarios().then();
    }

    @Override
    public Mono<Void> actualizarRol(UUID id, String rol) {
        return appUserRepository.actualizarRol(id, rol).then();
    }

    @Override
    public Mono<Void> actualizarEstado(UUID id, boolean activo) {
        return appUserRepository.actualizarEstado(id, activo).then();
    }

    @Override
    public Mono<Void> actualizarContrasena(
            UUID id,
            String passwordHash,
            boolean debeCambiarla,
            @Nullable OffsetDateTime temporalVence) {
        return appUserRepository
                .actualizarContrasena(id, passwordHash, debeCambiarla, temporalVence)
                .then();
    }

    @Override
    public Mono<Void> registrarAcceso(UUID id, OffsetDateTime cuando) {
        return appUserRepository.registrarAcceso(id, cuando).then();
    }

    @Override
    public Mono<AppUser> buscarPorId(UUID id) {
        return appUserRepository.findById(id);
    }

    @Override
    public Mono<AppUser> buscarPorEmail(String email) {
        return appUserRepository.findByEmail(email);
    }

    @Override
    public Mono<Boolean> existeEmail(String email) {
        return appUserRepository.existsByEmail(email);
    }

    @Override
    public Mono<Long> contar(UserFilter filtro) {
        return appUserRepository.contarFiltrados(filtro.rol(), filtro.active(), filtro.patron());
    }

    @Override
    public Mono<Long> contarActivosCon(Permission permiso, OffsetDateTime ahora) {
        return appUserRepository.contarActivosConPermiso(permiso.name(), ahora);
    }

    @Override
    public Flux<AppUser> listar(UserFilter filtro, PageParams pagina) {
        return appUserRepository.findPagina(
                filtro.rol(),
                filtro.active(),
                filtro.patron(),
                pagina.size(),
                pagina.desplazamiento());
    }
}
