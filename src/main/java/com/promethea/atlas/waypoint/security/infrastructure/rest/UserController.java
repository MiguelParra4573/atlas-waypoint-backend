package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.auditoria.AccionAuditada;
import com.promethea.atlas.waypoint.security.application.UserFilter;
import com.promethea.atlas.waypoint.security.application.UserService;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Crea un usuario",
            description =
                    "Crea un usuario con correo, nombre completo y rol, y opcionalmente celular,"
                            + " cargo y cédula. Devuelve 201 con Location y el cuerpo con la"
                            + " temporal.")
    @ApiResponse(responseCode = "201", description = "Usuario creado correctamente")
    @ApiResponse(responseCode = "409", description = "El correo o la cédula ya existen")
    @ApiResponse(responseCode = "422", description = "Datos inválidos en la solicitud")
    public Mono<ResponseEntity<CreatedUserResponse>> crear(
            @Valid @RequestBody UserRequest request) {
        return service.crear(request.datos(), request.role())
                .map(
                        r ->
                                ResponseEntity.created(URI.create("/users/" + r.user().id()))
                                        .body(CreatedUserResponse.desde(r)));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Datos completos de un usuario",
            description = "Lo mismo que trae la lista y además la cédula.")
    @ApiResponse(responseCode = "200", description = "Usuario devuelto correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    public Mono<UserDetailResponse> obtener(@PathVariable UUID id) {
        return service.obtener(id).map(UserDetailResponse::desde);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Edita los datos y el rol de un usuario",
            description =
                    "Reemplaza correo, nombre, celular, cargo, cédula y rol. Un campo opcional"
                            + " que no llega queda sin valor.")
    @ApiResponse(responseCode = "200", description = "Usuario actualizado correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(
            responseCode = "409",
            description =
                    "Correo o cédula repetidos, cambio del propio rol, o el sistema quedaría sin"
                            + " quien gestione usuarios")
    @ApiResponse(responseCode = "422", description = "Datos inválidos en la solicitud")
    public Mono<UserDetailResponse> editar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UserRequest request,
            ServerWebExchange peticion) {
        return quienPide(jwt)
                .flatMap(actor -> service.editar(id, actor, request.datos(), request.role()))
                .doOnNext(
                        edicion -> {
                            if (edicion.cambioDeRol()) {
                                peticion.getAttributes()
                                        .put(AccionAuditada.ATRIBUTO, AccionAuditada.CAMBIAR_ROL);
                            }
                        })
                .map(edicion -> UserDetailResponse.desde(edicion.usuario()));
    }

    @PutMapping("/{id}/role")
    @Operation(
            summary = "Cambia el rol de un usuario",
            description =
                    "Cambia el rol de un usuario existente. Devuelve 200 con la información"
                            + " actualizada del usuario.")
    @ApiResponse(responseCode = "200", description = "Rol del usuario cambiado correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(
            responseCode = "409",
            description =
                    "Es el propio rol, o el sistema quedaría sin ningún usuario activo que gestione"
                            + " usuarios")
    @ApiResponse(responseCode = "422", description = "Datos inválidos en la solicitud")
    public Mono<UserResponse> cambiarRol(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody RoleChangeRequest request) {
        return quienPide(jwt)
                .flatMap(actor -> service.cambiarRol(id, actor, request.role()))
                .map(UserResponse::desde);
    }

    @PostMapping("/{id}/reset-password")
    @Operation(
            summary = "Restablece la contraseña de un usuario",
            description =
                    "Genera una contraseña temporal, que sale una sola vez en la respuesta, y"
                            + " cierra todas las sesiones de ese usuario.")
    @ApiResponse(responseCode = "200", description = "Contraseña restablecida")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(responseCode = "409", description = "Es la propia, o el usuario está inactivo")
    public Mono<CreatedUserResponse> restablecer(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return quienPide(jwt)
                .flatMap(actor -> service.restablecerContrasena(id, actor))
                .map(CreatedUserResponse::desde);
    }

    @PostMapping("/{id}/deactivate")
    @Operation(
            summary = "Desactiva un usuario",
            description =
                    "Desactiva un usuario existente. Es idempotente: desactivarlo otra vez no"
                            + " vuelve a guardar.")
    @ApiResponse(responseCode = "200", description = "Usuario desactivado correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(
            responseCode = "409",
            description = "Dejaría el sistema sin ningún usuario activo que gestione usuarios")
    public Mono<UserResponse> desactivar(@PathVariable UUID id) {
        return service.desactivar(id).map(UserResponse::desde);
    }

    @PostMapping("/{id}/reactivate")
    @Operation(
            summary = "Reactiva un usuario",
            description =
                    "Reactiva un usuario existente. Con newPassword=true genera una contraseña"
                            + " temporal nueva, que sale una sola vez en la respuesta.")
    @ApiResponse(responseCode = "200", description = "Usuario reactivado correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    @ApiResponse(
            responseCode = "409",
            description = "newPassword=true sobre un usuario que ya está activo")
    public Mono<CreatedUserResponse> reactivar(
            @PathVariable UUID id, @RequestParam(defaultValue = "false") boolean newPassword) {
        return service.reactivar(id, newPassword).map(CreatedUserResponse::desde);
    }

    @GetMapping
    @Operation(
            summary = "Lista usuarios con paginación",
            description =
                    "Devuelve activos e inactivos ordenados por correo. Filtros opcionales: role"
                        + " (código exacto), active (true/false) y q (texto en correo o nombre). El"
                        + " tamaño de página se recorta a 200.")
    @ApiResponse(responseCode = "200", description = "Lista de usuarios obtenida correctamente")
    public Mono<UserPageResponse> listar(
            @Nullable @RequestParam(required = false) String role,
            @Nullable @RequestParam(required = false) Boolean active,
            @Nullable @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return service.listar(new UserFilter(role, active, q), new PageParams(page, size))
                .map(UserPageResponse::desde);
    }

    /** Quien hace la petición sale de su token, nunca de la ruta ni del cuerpo. */
    private static Mono<UUID> quienPide(Jwt jwt) {
        return Mono.justOrEmpty(jwt.getSubject())
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .map(UUID::fromString);
    }
}
