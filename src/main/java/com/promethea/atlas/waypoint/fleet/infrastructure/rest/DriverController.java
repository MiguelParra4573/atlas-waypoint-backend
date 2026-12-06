package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/drivers")
public class DriverController {

    private final DriverService service;

    public DriverController(DriverService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Crea un nuevo conductor",
            description = "Crea un nuevo conductor en el sistema.")
    @ApiResponse(responseCode = "201", description = "Conductor creado exitosamente")
    @ApiResponse(responseCode = "422", description = "Datos inválidos o documento repetido")
    public Mono<ResponseEntity<DriverResponse>> crear(@Valid @RequestBody DriverRequest request) {
        return service.crear(request.fullName(), request.document())
                .map(DriverResponse::desde)
                .map(
                        driver ->
                                ResponseEntity.created(URI.create("/drivers/" + driver.id()))
                                        .body(driver));
    }

    @GetMapping
    @Operation(
            summary = "Lista los conductores",
            description = "Obtiene una lista paginada de conductores.")
    @ApiResponse(responseCode = "200", description = "Lista de conductores obtenida exitosamente.")
    public Mono<ResponseEntity<DriverPageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return service.listar(new PageParams(page, size))
                .map(DriverPageResponse::desde)
                .map(ResponseEntity::ok);
    }
}
