package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.application.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
public class RoleController {

    private final RoleService service;

    public RoleController(RoleService service) {
        this.service = service;
    }

    @GetMapping("/permissions")
    @Operation(
            summary = "Lista de permisos",
            description = "Devuelve la lista de todos los permisos del sistema.")
    @ApiResponse(responseCode = "200", description = "Lista de permisos devuelta correctamente.")
    public ResponseEntity<Flux<PermissionResponse>> permisos() {
        return ResponseEntity.ok(service.permisos().map(PermissionResponse::desde));
    }

    @GetMapping("/roles")
    @Operation(
            summary = "Lista de roles",
            description = "Devuelve una lista paginada de todos los roles del sistema.")
    @ApiResponse(responseCode = "200", description = "Lista de roles devuelta correctamente.")
    public ResponseEntity<Mono<RolePageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(
                service.listar(new PageParams(page, size)).map(RolePageResponse::desde));
    }

    @PostMapping("/roles")
    @Operation(summary = "Crear un nuevo rol", description = "Crea un nuevo rol en el sistema.")
    @ApiResponse(responseCode = "201", description = "Rol creado correctamente.")
    @ApiResponse(responseCode = "409", description = "El código del rol ya existe.")
    @ApiResponse(responseCode = "422", description = "Datos de entrada inválidos.")
    public Mono<ResponseEntity<RoleResponse>> crear(@Valid @RequestBody RoleRequest request) {
        return service.crear(
                        request.code(),
                        request.name(),
                        request.description(),
                        request.permissions())
                .map(
                        rol ->
                                ResponseEntity.created(URI.create("/roles/" + rol.code()))
                                        .body(RoleResponse.desde(rol)));
    }

    @PutMapping("/roles/{code}")
    @Operation(
            summary = "Editar un rol existente",
            description = "Actualiza la información de un rol existente en el sistema.")
    @ApiResponse(responseCode = "200", description = "Rol actualizado correctamente.")
    @ApiResponse(responseCode = "404", description = "El rol no existe.")
    @ApiResponse(
            responseCode = "409",
            description = "Dejaría el sistema sin ningún usuario activo que gestione usuarios.")
    @ApiResponse(responseCode = "422", description = "Datos de entrada inválidos.")
    public ResponseEntity<Mono<RoleResponse>> editar(
            @PathVariable String code, @Valid @RequestBody RoleUpdateRequest request) {
        return ResponseEntity.ok(
                service.editar(code, request.name(), request.description(), request.permissions())
                        .map(RoleResponse::desde));
    }

    @DeleteMapping("/roles/{code}")
    @Operation(summary = "Eliminar un rol", description = "Elimina un rol existente del sistema.")
    @ApiResponse(responseCode = "204", description = "Rol eliminado correctamente.")
    @ApiResponse(responseCode = "404", description = "El rol no existe.")
    @ApiResponse(
            responseCode = "409",
            description = "El rol no se puede eliminar debido a dependencias existentes.")
    public Mono<ResponseEntity<Void>> borrar(@PathVariable String code) {
        return service.borrar(code).then(Mono.just(ResponseEntity.noContent().build()));
    }
}
