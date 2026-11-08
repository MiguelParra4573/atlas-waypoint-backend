package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

/*
CLASE       VehicleControllerTests (prueba de integración de la API, Postgres real)
PARA QUÉ    Demuestra el "Hecho cuando" de la Fase 1 para la ficha P01: los endpoints CRUD pasan sus
            pruebas contra un Postgres real en Testcontainers.
SE USA EN   ./mvnw verify, con Podman o Docker encendido.

PREPARACIÓN
  1. Anotar con @Import(TestcontainersConfiguration.class), @SpringBootTest y
     @AutoConfigureWebTestClient, como las pruebas de repositorio que ya existen.
  2. Inyectar WebTestClient, DatabaseCleaner y DeliveryRepository con @Autowired en campos: en
     las pruebas está permitido.
  3. Limpiar la base en un @BeforeEach con limpiador.limpiar().

PRUEBAS A ESCRIBIR, EN ORDEN
  1. altaDevuelve201ConLocationYQuedaIdle: POST con placa nueva; 201, cabecera Location con el id,
     y el cuerpo trae status IDLE sin haberlo pedido.
  2. altaConPlacaRepetidaDevuelve422SinSegundaFila: dos POST con la misma placa; el segundo da 422
     con application/problem+json, y en la base queda una sola fila.
  3. altaConDatosInvalidosDevuelve422ConLosCampos: plate vacío y capacityKg negativo; 422 y la
     propiedad errors nombra los dos campos.
  4. editarUnVehiculoInexistenteDevuelve404.
  5. editarConservaLaPlaca: PUT con otro tipo; 200 y la misma placa.
  6. retiradoNoVuelveAOperarDevuelve422.
  7. retirarConEntregaEnTransitoDevuelve409YNoCambiaElEstado: insertar una entrega IN_TRANSIT del
     vehículo con DeliveryRepository; el POST de retiro da 409 y un GET posterior lo muestra en su
     estado anterior.
  8. retiradoNoApareceEnElListado: el GET del listado no lo trae y el total no lo cuenta.
  9. listadoNuncaDevuelveMasDe200: insertar 201 vehículos y pedir size=500; llegan 200 y size
     dice 200.

LISTO CUANDO
  Las nueve pruebas pasan con ./mvnw verify y cubren los criterios de aceptación 1, 2, 4, 5 y 6
  de la ficha P01.

PARA ENTENDER
  Patrón    Prueba de punta a punta del módulo: HTTP real, base real, sin simular nada propio.
  Hilos     WebTestClient espera cada respuesta dentro de la prueba; está bien porque es src/test.
  Funciones Consumer en consumeWith(respuesta -> ...) para revisar el cuerpo.
  Evita     Probar la autorización por rol aquí: es de la Fase 2, cuando exista el módulo security.
*/
class VehicleControllerTests {}
