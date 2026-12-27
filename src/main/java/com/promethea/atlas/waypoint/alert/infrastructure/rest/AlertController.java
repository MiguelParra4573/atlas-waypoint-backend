package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.alert.application.BandejaDeAlertas;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.InvalidAlertFilterException;
import com.promethea.atlas.waypoint.common.PageParams;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Controlador REST de P15: el panel, la bandeja por vehículo y el reconocimiento. */
@RestController
public class AlertController {

    private final AlertService service;
    private final BandejaDeAlertas bandeja;

    public AlertController(AlertService service, BandejaDeAlertas bandeja) {
        this.service = service;
        this.bandeja = bandeja;
    }

    @GetMapping("/alerts")
    @Operation(
            summary = "Panel de alertas",
            description = "Devuelve una página de las alertas abiertas, las más nuevas primero.")
    @ApiResponse(responseCode = "200", description = "Página de alertas devuelta correctamente.")
    public Mono<AlertPageResponse> abiertas(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return service.abiertas(new PageParams(page, size)).map(AlertPageResponse::desde);
    }

    @GetMapping("/alerts/inbox")
    @Operation(
            summary = "Bandeja de alertas",
            description =
                    "Una fila por vehículo con todas sus alertas abiertas que cumplan los filtros."
                            + " type, severity y status (ACTIVE o ACKNOWLEDGED) van en mayúsculas;"
                            + " q es parte de la placa. Los contadores y los totales son de las"
                            + " alertas filtradas; total cuenta vehículos. Orden: gravedad máxima,"
                            + " disparo más reciente e id del vehículo. Sin vehículos dados de"
                            + " baja.")
    @ApiResponse(responseCode = "200", description = "Página de vehículos devuelta.")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token.")
    @ApiResponse(responseCode = "403", description = "Falta el permiso VER_OPERACION.")
    @ApiResponse(responseCode = "422", description = "Un filtro tiene un valor que no existe.")
    public Mono<BandejaResponse> bandeja(
            @RequestParam(required = false) @Nullable String type,
            @RequestParam(required = false) @Nullable String severity,
            @RequestParam(required = false) @Nullable String status,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        BandejaDeAlertas.Filtro filtro =
                new BandejaDeAlertas.Filtro(
                        valor("type", "tipo", type, EnumSet.allOf(AlertType.class)),
                        valor("severity", "gravedad", severity, EnumSet.allOf(AlertSeverity.class)),
                        valor(
                                "status",
                                "estado",
                                status,
                                EnumSet.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED)),
                        q);
        return bandeja.consultar(filtro, new PageParams(page, size)).map(BandejaResponse::desde);
    }

    /** El enumerado con ese nombre exacto; nulo si el parámetro no viene. */
    private static <E extends Enum<E>> @Nullable E valor(
            String campo, String nombre, @Nullable String texto, Set<E> admitidos) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return admitidos.stream()
                .filter(e -> e.name().equals(texto))
                .findFirst()
                .orElseThrow(() -> new InvalidAlertFilterException(campo, nombre, texto));
    }

    @PostMapping("/alerts/{id}/acknowledge")
    @Operation(
            summary = "Reconocer una alerta",
            description = "Deja constancia de quién vio la alerta; la alerta sigue abierta.")
    @ApiResponse(responseCode = "200", description = "Alerta reconocida correctamente.")
    @ApiResponse(responseCode = "404", description = "La alerta no existe.")
    @ApiResponse(responseCode = "409", description = "La alerta ya estaba reconocida o resuelta.")
    public Mono<AlertResponse> reconocer(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID usuario = UUID.fromString(jwt.getSubject());
        return service.reconocer(id, usuario).map(AlertResponse::desde);
    }

    @PostMapping("/alerts/acknowledge")
    @Operation(
            summary = "Reconocer varias alertas",
            description =
                    "Reconoce de 1 a 200 alertas; los ids repetidos cuentan una vez. En skipped"
                            + " quedan las que no existen o ya no estaban activas.")
    @ApiResponse(responseCode = "200", description = "Lote procesado.")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token.")
    @ApiResponse(responseCode = "403", description = "Falta el permiso RECONOCER_ALERTAS.")
    @ApiResponse(responseCode = "422", description = "Lista vacía, con nulos o de más de 200.")
    public Mono<ReconocimientoResponse> reconocerVarias(
            @Valid @RequestBody ReconocerAlertasRequest request, @AuthenticationPrincipal Jwt jwt) {
        UUID usuario = UUID.fromString(jwt.getSubject());
        return service.reconocerVarias(request.ids(), usuario).map(ReconocimientoResponse::desde);
    }
}
