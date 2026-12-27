package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CalendarioDeFeriados;
import com.promethea.atlas.waypoint.alert.application.ResumenDeCarga;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Controlador REST de P22: el calendario de feriados. */
@RestController
@RequestMapping("/holidays")
public class HolidayController {

    private final CalendarioDeFeriados calendario;

    public HolidayController(CalendarioDeFeriados calendario) {
        this.calendario = calendario;
    }

    @GetMapping
    @Operation(summary = "Feriados de un año", description = "Sin year, el año actual en Ecuador.")
    @ApiResponse(responseCode = "200", description = "Lista ordenada por fecha.")
    @ApiResponse(responseCode = "422", description = "Año fuera de 2000 a 2100.")
    public Mono<List<HolidayResponse>> listar(
            @RequestParam(required = false) @Nullable String year) {
        return calendario.delAnio(year).map(HolidayResponse::desde).collectList();
    }

    @PostMapping
    @Operation(summary = "Añadir un feriado o una suspensión")
    @ApiResponse(responseCode = "201", description = "Creado.")
    @ApiResponse(responseCode = "409", description = "La fecha ya está en el calendario.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<ResponseEntity<HolidayResponse>> crear(@Valid @RequestBody HolidayRequest cuerpo) {
        return calendario
                .crear(cuerpo.aCambio())
                .map(HolidayResponse::desde)
                .map(
                        creado ->
                                ResponseEntity.created(URI.create("/holidays/" + creado.id()))
                                        .body(creado));
    }

    @PostMapping("/bulk")
    @Operation(
            summary = "Cargar varios feriados de una vez",
            description = "De 1 a 366 días, todos o ninguno. onExisting: SKIP o UPDATE.")
    @ApiResponse(responseCode = "200", description = "Cuántos se crearon, cambiaron u omitieron.")
    @ApiResponse(responseCode = "409", description = "Otra escritura ocupó una de las fechas.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos, con todos los errores.")
    public Mono<ResumenDeCarga> cargar(@RequestBody HolidayBulkRequest cuerpo) {
        return calendario.cargar(cuerpo.filas(), cuerpo.siExiste());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar un feriado")
    @ApiResponse(responseCode = "200", description = "Guardado.")
    @ApiResponse(responseCode = "404", description = "No existe.")
    @ApiResponse(responseCode = "409", description = "La fecha ya está en el calendario.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<HolidayResponse> editar(
            @PathVariable UUID id, @Valid @RequestBody HolidayRequest cuerpo) {
        return calendario.editar(id, cuerpo.aCambio()).map(HolidayResponse::desde);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un feriado")
    @ApiResponse(responseCode = "204", description = "Borrado.")
    @ApiResponse(responseCode = "404", description = "No existe.")
    public Mono<Void> borrar(@PathVariable UUID id) {
        return calendario.borrar(id);
    }
}
