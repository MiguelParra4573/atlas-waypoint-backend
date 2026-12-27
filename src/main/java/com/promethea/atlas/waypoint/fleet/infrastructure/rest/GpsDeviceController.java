package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GpsDeviceService;
import com.promethea.atlas.waypoint.fleet.application.SenalesDeDispositivos;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/gps-devices")
public class GpsDeviceController {

    private final GpsDeviceService service;

    private final SenalesDeDispositivos senales;

    public GpsDeviceController(GpsDeviceService service, SenalesDeDispositivos senales) {
        this.service = service;
        this.senales = senales;
    }

    @GetMapping
    @Operation(
            summary = "Lista los dispositivos GPS",
            description = "Filtros: vehicleId y active (true por defecto, false o all).")
    @ApiResponse(responseCode = "200", description = "Lista paginada de dispositivos")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<GpsDevicePageResponse> listar(
            @RequestParam(required = false) @Nullable UUID vehicleId,
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.defer(
                        () ->
                                service.listar(
                                        vehicleId,
                                        FiltroActivo.aFiltro(active),
                                        new PageParams(page, size)))
                .flatMap(
                        pagina ->
                                senales.deVarios(
                                                pagina.items().stream()
                                                        .map(GpsDevice::imei)
                                                        .toList())
                                        .map(
                                                estados ->
                                                        GpsDevicePageResponse.desde(
                                                                pagina, estados)));
    }

    @PostMapping
    @Operation(summary = "Registra un dispositivo GPS")
    @ApiResponse(responseCode = "201", description = "Dispositivo registrado, libre y activo")
    @ApiResponse(responseCode = "409", description = "El IMEI ya existe")
    @ApiResponse(responseCode = "422", description = "IMEI o modelo inválidos")
    public Mono<ResponseEntity<GpsDeviceResponse>> registrar(
            @Valid @RequestBody GpsDeviceRequest request) {
        return conSenales(service.registrar(request.imei(), request.model()))
                .map(d -> ResponseEntity.created(URI.create("/gps-devices/" + d.id())).body(d));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita IMEI y modelo de un dispositivo")
    @ApiResponse(responseCode = "200", description = "Dispositivo actualizado")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    @ApiResponse(responseCode = "409", description = "El IMEI es de otro dispositivo")
    public Mono<GpsDeviceResponse> editar(
            @PathVariable UUID id, @Valid @RequestBody GpsDeviceRequest request) {
        return conSenales(service.editar(id, request.imei(), request.model()));
    }

    @PatchMapping("/{id}")
    @Operation(
            summary = "Da de baja o reactiva un dispositivo",
            description = "Idempotente. Dar de baja libera el vehículo del dispositivo.")
    @ApiResponse(responseCode = "200", description = "Dispositivo actualizado")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    public Mono<GpsDeviceResponse> cambiarActividad(
            @PathVariable UUID id, @Valid @RequestBody ActivoRequest request) {
        return conSenales(service.cambiarActividad(id, request.active()));
    }

    @PutMapping("/{id}/vehicle")
    @Operation(summary = "Asigna el dispositivo a un vehículo")
    @ApiResponse(responseCode = "200", description = "Dispositivo asignado")
    @ApiResponse(responseCode = "404", description = "Dispositivo o vehículo no encontrado")
    @ApiResponse(
            responseCode = "409",
            description =
                    "Dispositivo de baja o en otro vehículo, o el vehículo ya tiene uno activo")
    @ApiResponse(responseCode = "422", description = "Vehículo retirado")
    public Mono<GpsDeviceResponse> asignar(
            @PathVariable UUID id, @Valid @RequestBody GpsDeviceVehicleRequest request) {
        return conSenales(service.asignar(id, request.vehicleId()));
    }

    @PostMapping("/{id}/token")
    @Operation(
            summary = "Genera el token de ingesta del dispositivo",
            description =
                    "Devuelve el token una sola vez; solo se guarda su hash. Generar otro invalida"
                            + " el anterior. El dispositivo lo manda a /ingesta/osmand.")
    @ApiResponse(responseCode = "200", description = "Token generado: {token}")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    @ApiResponse(responseCode = "409", description = "Dispositivo de baja")
    public Mono<TokenDeDispositivoResponse> generarToken(@PathVariable UUID id) {
        return service.generarToken(id).map(TokenDeDispositivoResponse::new);
    }

    @DeleteMapping("/{id}/vehicle")
    @Operation(summary = "Libera el dispositivo de su vehículo", description = "Idempotente.")
    @ApiResponse(responseCode = "200", description = "Dispositivo libre")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    public Mono<GpsDeviceResponse> liberar(@PathVariable UUID id) {
        return conSenales(service.liberar(id));
    }

    @GetMapping("/{id}/connection")
    @Operation(
            summary = "Estado de la conexión de un dispositivo",
            description =
                    "Última señal, último rechazo y datos de la última lectura aceptada, sin"
                            + " caché. Sirve para probar la conexión consultándolo cada pocos"
                            + " segundos.")
    @ApiResponse(responseCode = "200", description = "Estado; los campos sin datos son nulos")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    public Mono<ResponseEntity<ConexionResponse>> conexion(@PathVariable UUID id) {
        return service.obtener(id)
                .flatMap(d -> senales.deUno(d.imei()))
                .map(
                        estado ->
                                ResponseEntity.ok()
                                        .cacheControl(CacheControl.noStore())
                                        .body(ConexionResponse.desde(estado)));
    }

    private Mono<GpsDeviceResponse> conSenales(Mono<GpsDevice> dispositivo) {
        return dispositivo.flatMap(
                d -> senales.deUno(d.imei()).map(estado -> GpsDeviceResponse.desde(d, estado)));
    }
}
