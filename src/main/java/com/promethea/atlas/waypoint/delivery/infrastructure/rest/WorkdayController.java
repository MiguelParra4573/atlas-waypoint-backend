package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.common.ParametrosDeFiltro;
import com.promethea.atlas.waypoint.common.auditoria.AccionAuditada;
import com.promethea.atlas.waypoint.delivery.application.CargaDePaquetes;
import com.promethea.atlas.waypoint.delivery.application.CicloDeJornada;
import com.promethea.atlas.waypoint.delivery.application.EdicionDeJornada;
import com.promethea.atlas.waypoint.delivery.application.FiltroDeJornadas;
import com.promethea.atlas.waypoint.delivery.application.RevisionDePaquetes;
import com.promethea.atlas.waypoint.delivery.application.WorkdayService;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/workdays")
public class WorkdayController {

    private final RevisionDePaquetes revision;
    private final CargaDePaquetes carga;
    private final WorkdayService jornadas;
    private final EdicionDeJornada edicion;
    private final CicloDeJornada ciclo;

    public WorkdayController(
            RevisionDePaquetes revision,
            CargaDePaquetes carga,
            WorkdayService jornadas,
            EdicionDeJornada edicion,
            CicloDeJornada ciclo) {
        this.revision = revision;
        this.carga = carga;
        this.jornadas = jornadas;
        this.edicion = edicion;
        this.ciclo = ciclo;
    }

    @PostMapping("/preview")
    @Operation(
            summary = "Revisa una lista de paquetes sin guardar nada",
            description =
                    "Cada fila sale correcta (OK), con sus errores (ERROR) o con la dirección por"
                            + " ubicar (UNRESOLVED), y el peso por vehículo y día.")
    @ApiResponse(responseCode = "200", description = "Resultado de cada fila")
    @ApiResponse(responseCode = "413", description = "La lista pesa demasiado")
    @ApiResponse(responseCode = "422", description = "Sin centro, sin filas o con más de 500")
    public Mono<WorkdayPreviewResponse> revisar(@Valid @RequestBody WorkdayPreviewRequest request) {
        return revision.revisar(request.centerId(), request.filas())
                .map(WorkdayPreviewResponse::desde);
    }

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Guarda una lista revisada como jornadas en borrador",
            description =
                    "Una jornada por vehículo y día, con el orden sugerido y el trazo. Si el"
                        + " vehículo ya tiene un borrador ese día desde el mismo centro, le suma"
                        + " los paquetes. Se guarda todo o nada. Si el motor de rutas no responde,"
                        + " la jornada queda en el orden de la lista y sin trazo.")
    @ApiResponse(responseCode = "201", description = "Jornadas creadas o ampliadas")
    @ApiResponse(responseCode = "409", description = "Otra petición se adelantó: no se guarda nada")
    @ApiResponse(responseCode = "413", description = "La lista pesa demasiado")
    @ApiResponse(responseCode = "422", description = "Alguna fila con error o sin ubicar")
    public Mono<WorkdayBulkResponse> guardar(
            @Valid @RequestBody WorkdayPreviewRequest request, ServerWebExchange exchange) {
        return carga.guardar(request.centerId(), request.filas())
                .doOnNext(
                        guardadas ->
                                exchange.getAttributes()
                                        .put(
                                                AccionAuditada.ATRIBUTO_ENTIDADES,
                                                guardadas.stream().map(Workday::id).toList()))
                .flatMap(jornadas::detallar)
                .map(WorkdayBulkResponse::desde);
    }

    @GetMapping
    @Operation(
            summary = "Lista las jornadas de un rango de días",
            description =
                    "Por fecha y placa, sin paginar. from y to (AAAA-MM-DD, incluidos) son"
                            + " obligatorios, con 31 días como máximo.")
    @ApiResponse(responseCode = "200", description = "Resumen de cada jornada")
    @ApiResponse(responseCode = "422", description = "Falta una fecha o un filtro no es válido")
    public Mono<List<WorkdaySummaryResponse>> listar(
            @Nullable @RequestParam(required = false) String from,
            @Nullable @RequestParam(required = false) String to,
            @Nullable @RequestParam(required = false) String vehicleId,
            @Nullable @RequestParam(required = false) String status) {
        return Mono.fromCallable(
                        () ->
                                new FiltroDeJornadas(
                                        dia("from", from, "Indica la fecha inicial."),
                                        dia("to", to, "Indica la fecha final."),
                                        ParametrosDeFiltro.uuid("vehicleId", vehicleId),
                                        ParametrosDeFiltro.opcion(
                                                WorkdayStatus.class, "status", status)))
                .flatMap(jornadas::listar)
                .map(lista -> lista.stream().map(WorkdaySummaryResponse::desde).toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Una jornada con sus paradas, su trazo y sus paquetes")
    @ApiResponse(responseCode = "200", description = "Jornada encontrada")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    public Mono<WorkdayResponse> buscar(@PathVariable UUID id) {
        return jornadas.buscar(id).map(WorkdayResponse::desde);
    }

    @PostMapping("/{id}/route")
    @Operation(
            summary = "Reintenta el trazo de un borrador que se quedó sin él",
            description =
                    "No cambia el orden de las paradas. Si el motor de rutas sigue sin responder,"
                            + " la jornada vuelve igual, con route.status MISSING.")
    @ApiResponse(responseCode = "200", description = "La jornada, con trazo o todavía sin él")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(responseCode = "409", description = "La jornada cambió o no está en borrador")
    public Mono<WorkdayResponse> trazar(
            @PathVariable UUID id, @Valid @RequestBody WorkdayVersionRequest request) {
        return jornadas.trazar(id, request.version()).map(WorkdayResponse::desde);
    }

    @PutMapping("/{id}/order")
    @Operation(
            summary = "Cambia el orden de las paradas de un borrador",
            description =
                    "Recalcula el trazo y las horas en ese orden. Si el motor de rutas no responde,"
                            + " el orden se guarda y la jornada queda sin trazo.")
    @ApiResponse(responseCode = "200", description = "La jornada con el orden nuevo")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(responseCode = "409", description = "La jornada cambió o no está en borrador")
    @ApiResponse(responseCode = "422", description = "Falta, sobra o se repite una parada")
    public Mono<WorkdayResponse> ordenar(
            @PathVariable UUID id, @Valid @RequestBody StopOrderRequest request) {
        return edicion.ordenar(id, request.version(), request.stopIds())
                .map(WorkdayResponse::desde);
    }

    @PostMapping("/{id}/packages")
    @Operation(
            summary = "Agrega un paquete a un borrador",
            description =
                    "Se revisa como una fila de /workdays/preview, con los mismos nombres de campo"
                            + " en errors. Si abre una parada nueva, va al final y se recalcula el"
                            + " trazo.")
    @ApiResponse(responseCode = "200", description = "La jornada con el paquete")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(
            responseCode = "409",
            description = "La jornada cambió, no está en borrador u otra petición usó el código")
    @ApiResponse(responseCode = "422", description = "Datos con error o dirección sin ubicar")
    public Mono<WorkdayResponse> agregar(
            @PathVariable UUID id, @Valid @RequestBody WorkdayPackageRequest request) {
        return edicion.agregar(id, request.version(), request.paquete())
                .map(WorkdayResponse::desde);
    }

    @DeleteMapping("/{id}/packages/{deliveryId}")
    @Operation(
            summary = "Quita un paquete de un borrador",
            description =
                    "Lo borra: su código se puede volver a cargar. Si su parada se queda sin"
                            + " paquetes, desaparece y se recalcula el trazo.")
    @ApiResponse(responseCode = "200", description = "La jornada sin el paquete")
    @ApiResponse(responseCode = "400", description = "Falta la versión")
    @ApiResponse(responseCode = "404", description = "La jornada no existe o no lleva el paquete")
    @ApiResponse(
            responseCode = "409",
            description =
                    "La jornada cambió, no está en borrador o es su único paquete: se cancela")
    public Mono<WorkdayResponse> quitar(
            @PathVariable UUID id, @PathVariable UUID deliveryId, @RequestParam int version) {
        return edicion.quitar(id, version, deliveryId).map(WorkdayResponse::desde);
    }

    @PostMapping("/{id}/confirm")
    @Operation(
            summary = "Confirma un borrador: queda listo para salir",
            description =
                    "Sus paquetes quedan asignados al vehículo. Pasarse de la hora límite no impide"
                            + " confirmar.")
    @ApiResponse(responseCode = "200", description = "La jornada confirmada")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(
            responseCode = "409",
            description =
                    "La jornada cambió o no está en borrador; o tiene exceso de peso, le falta el"
                            + " trazo, no lleva paquetes, su fecha pasó o su vehículo no está"
                            + " operativo")
    public Mono<WorkdayResponse> confirmar(
            @PathVariable UUID id, @Valid @RequestBody WorkdayVersionRequest request) {
        return ciclo.confirmar(id, request.version()).map(WorkdayResponse::desde);
    }

    @PostMapping("/{id}/reopen")
    @Operation(
            summary = "Vuelve a borrador una jornada confirmada que no ha salido",
            description = "Sus paquetes siguen en ella, sin vehículo hasta confirmarla otra vez.")
    @ApiResponse(responseCode = "200", description = "La jornada en borrador")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(responseCode = "409", description = "La jornada cambió o no está confirmada")
    public Mono<WorkdayResponse> reabrir(
            @PathVariable UUID id, @Valid @RequestBody WorkdayVersionRequest request) {
        return ciclo.reabrir(id, request.version()).map(WorkdayResponse::desde);
    }

    @PostMapping("/{id}/cancel")
    @Operation(
            summary = "Cancela una jornada que no ha salido",
            description =
                    "Sus paquetes quedan libres, sin jornada ni vehículo, y el vehículo puede tener"
                            + " otra jornada ese día. La cancelada conserva sus paradas, vacías.")
    @ApiResponse(responseCode = "200", description = "La jornada cancelada")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(responseCode = "409", description = "La jornada cambió, ya salió o ya se canceló")
    public Mono<WorkdayResponse> cancelar(
            @PathVariable UUID id, @Valid @RequestBody WorkdayVersionRequest request) {
        return ciclo.cancelar(id, request.version()).map(WorkdayResponse::desde);
    }

    @PutMapping("/{id}/vehicle")
    @Operation(
            summary = "Pasa una jornada que no ha salido a otro vehículo",
            description = "Si está confirmada, sus paquetes pasan con ella.")
    @ApiResponse(responseCode = "200", description = "La jornada con su vehículo nuevo")
    @ApiResponse(responseCode = "404", description = "La jornada no existe")
    @ApiResponse(
            responseCode = "409",
            description = "La jornada cambió o ya salió, o el vehículo ya tiene una ese día")
    @ApiResponse(
            responseCode = "422",
            description = "El vehículo no existe, no está operativo o no tiene capacidad")
    public Mono<WorkdayResponse> cambiarVehiculo(
            @PathVariable UUID id, @Valid @RequestBody WorkdayVehicleRequest request) {
        return ciclo.cambiarVehiculo(id, request.version(), request.vehicleId())
                .map(WorkdayResponse::desde);
    }

    private static LocalDate dia(String parametro, @Nullable String valor, String siFalta) {
        LocalDate fecha = ParametrosDeFiltro.fecha(parametro, valor);
        if (fecha == null) {
            throw new FiltroInvalidoException(parametro, siFalta);
        }
        return fecha;
    }
}
