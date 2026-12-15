package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.application.UserStore;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateEmailException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.UUID;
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
    public Mono<AppUser> guardar(AppUser usuario) {
        return appUserRepository
                .save(usuario)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateEmailException(usuario.email()));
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
    public Mono<Long> contar() {
        return appUserRepository.count();
    }

    @Override
    public Mono<Long> contarActivosCon(Permission permiso) {
        return appUserRepository.contarActivosConPermiso(permiso.name());
    }

    @Override
    public Flux<AppUser> listar(PageParams pagina) {
        return appUserRepository.findPagina(pagina.size(), pagina.desplazamiento());
    }
}
