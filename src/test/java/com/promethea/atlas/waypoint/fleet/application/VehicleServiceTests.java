package com.promethea.atlas.waypoint.fleet.application;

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
class VehicleServiceTests {}
