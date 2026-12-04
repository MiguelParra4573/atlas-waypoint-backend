package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTransitionException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/*
CLASE       VehicleServiceTests (prueba unitaria del caso de uso, con StepVerifier)
PARA QUÉ    Demuestra cada camino de VehicleService con los dos puertos simulados.
SE USA EN   ./mvnw verify; no levanta Spring ni Postgres.

PREPARACIÓN
  1. Crear los dos puertos con Mockito.mock(VehicleStore.class) y
     Mockito.mock(OngoingDeliveries.class) en un @BeforeEach, y construir el servicio con new.
  2. Verificar cada resultado con StepVerifier.create(...).assertNext(...).verifyComplete(), o con
     expectError(Clase.class).verify() en los caminos de error.

PRUEBAS A ESCRIBIR, EN ORDEN
  1. crearDejaElVehiculoEnIdle: el puerto dice que la placa no existe; el vehículo guardado sale
     en IDLE.
  2. crearConPlacaRepetidaFallaSinGuardar: existePlaca responde verdadero; termina con
     DuplicatePlateException y guardar nunca se llama (verify con never()).
  3. editarUnVehiculoInexistenteFalla: buscarPorId responde vacío; termina con
     VehicleNotFoundException.
  4. editarConservaLaPlaca: el vehículo guardado tiene la placa original.
  5. noSePuedeLlevarAActivePorEstaRuta: cambiarEstado con destino ACTIVE termina con
     InvalidVehicleTransitionException.
  6. pasarDeActivoAMantenimientoConEntregasEnTransitoFalla: termina con VehicleInUseException.
  7. retirarConEntregasEnTransitoFallaSinGuardar: termina con VehicleInUseException y guardar
     nunca se llama.
  8. retirarSinEntregasDejaDecommissioned.
  9. listarCombinaPaginaYTotal: el PagedResult trae los elementos, el total y el size recortado.

LISTO CUANDO
  Las nueve pruebas pasan, y cubren la ficha P01 en los caminos 1, 3, 4 y 5 y en las etapas 1 a 5.

PARA ENTENDER
  Patrón    Dobles de prueba sobre puertos: como el servicio solo conoce interfaces, se prueba
            sin infraestructura. Es la ganancia concreta de la arquitectura hexagonal.
  Hilos     StepVerifier se suscribe y espera el resultado en la prueba; es el único lugar donde
            esperar está bien, porque las reglas de ArchUnit solo miran src/main.
  Funciones Consumer en assertNext(vehiculo -> assertThat(...)).
  Evita     Llamar a block() para comparar: StepVerifier también comprueba que el flujo termina.
*/
class VehicleServiceTests {

    private VehicleStore store;
    private OngoingDeliveries entregas;
    private VehicleService service;

    @BeforeEach
    void setUp() {
        store = mock(VehicleStore.class);
        entregas = mock(OngoingDeliveries.class);
        service = new VehicleService(store, entregas);
    }

    @Test
    void crearDejaElVehiculoEnIdle() {
        when(store.existePlaca("ABC123")).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.crear("ABC123", "camioneta", 1000);
        StepVerifier.create(resultado)
                .assertNext(v -> assertThat(v.status()).isEqualTo(VehicleStatus.IDLE))
                .verifyComplete();
    }

    @Test
    void crearConPlacaRepetidaFallaSinGuardar() {
        when(store.existePlaca("ABC123")).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.crear("ABC123", "camioneta", 1000);
        StepVerifier.create(resultado).expectError(DuplicatePlateException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarUnVehiculoInexistenteFalla() {
        when(store.buscarPorId(any())).thenReturn(Mono.empty());
        Mono<Vehicle> resultado = service.editar(UUID.randomUUID(), "camioneta", 1000);

        StepVerifier.create(resultado).expectError(VehicleNotFoundException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarConservaLaPlaca() {
        UUID id = UUID.randomUUID();
        String plate = "ABC123";
        String oldType = "camioneta";
        String newType = "camioneta grande";

        when(store.buscarPorId(any()))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        plate,
                                        oldType,
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.editar(id, newType, 1000);

        StepVerifier.create(resultado)
                .assertNext(
                        v -> {
                            assertThat(v.plate()).isEqualTo(plate);
                            assertThat(v.type()).isEqualTo(newType);
                        })
                .verifyComplete();
    }

    @Test
    void noSePuedeLlevarAActivePorEstaRuta() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(Mono.just(Vehicle.nuevo("ABC123", "camioneta", 1000)));

        Mono<Vehicle> resultado = service.cambiarEstado(id, VehicleStatus.ACTIVE);

        StepVerifier.create(resultado)
                .expectError(InvalidVehicleTransitionException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void pasarDeActivoAMantenimientoConEntregasEnTransitoFalla() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.ACTIVE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.cambiarEstado(id, VehicleStatus.MAINTENANCE);
        StepVerifier.create(resultado).expectError(VehicleInUseException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void retirarConEntregasEnTransitoFallaSinGuardar() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.retirar(id);
        StepVerifier.create(resultado).expectError(VehicleInUseException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void retirarSinEntregasDejaDecommissioned() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.retirar(id);
        StepVerifier.create(resultado)
                .assertNext(v -> assertThat(v.status()).isEqualTo(VehicleStatus.DECOMMISSIONED))
                .verifyComplete();
    }

    @Test
    void listarCombinaPaginaYTotal() {

        Vehicle vehicle1 = Vehicle.nuevo("ABC123", "camioneta", 1000);
        Vehicle vehicle2 = Vehicle.nuevo("DEF456", "camioneta", 1000);
        when(store.listarOperativos(any())).thenReturn(Flux.just(vehicle1, vehicle2));
        when(store.contarOperativos()).thenReturn(Mono.just(2L));

        Mono<PagedResult<Vehicle>> lista = service.listar(new PageParams(0, 500));

        StepVerifier.create(lista)
                .assertNext(
                        pagedResult -> {
                            assertThat(pagedResult.items()).hasSize(2);
                            assertThat(pagedResult.total()).isEqualTo(2L);
                            assertThat(pagedResult.size()).isEqualTo(200);
                        })
                .verifyComplete();
    }
}
