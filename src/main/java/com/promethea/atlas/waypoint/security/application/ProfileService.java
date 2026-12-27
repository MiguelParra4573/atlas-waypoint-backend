package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import com.promethea.atlas.waypoint.security.domain.RoleNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/** El perfil propio. El id sale siempre del token de quien pregunta, nunca de la petición. */
@Service
public class ProfileService {

    private final UserStore usuarios;
    private final RoleCatalogStore roles;

    public ProfileService(UserStore usuarios, RoleCatalogStore roles) {
        this.usuarios = usuarios;
        this.roles = roles;
    }

    /** Sesión inválida si el usuario ya no existe o está desactivado, aunque el token siga vivo. */
    public Mono<Profile> perfilDe(UUID userId) {
        return usuarios.buscarPorId(userId)
                .filter(AppUser::active)
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(
                        usuario ->
                                roles.buscarPorCodigo(usuario.role())
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new RoleNotFoundException(
                                                                        usuario.role())))
                                        .map(rol -> new Profile(usuario, rol)));
    }
}
