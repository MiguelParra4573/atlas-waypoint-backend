# Simulador de flota

Proceso P08 de la Fase 3: cada vehículo recorre una ruta y publica su posición en `telemetry.raw` cada 2 a
5 segundos, con ruido controlado y reproducible por semilla: excesos de velocidad, paradas, duplicados y
mensajes desordenados. Al terminar escribe un reporte con lo publicado.

Una ruta cuyo último punto es el primero se recorre siempre hacia adelante; una abierta, de ida y vuelta.
Las rutas se reparten por grupos de vehículos seguidos, en orden de placa y de nombre de ruta: con 100
operativos y 30 rutas, tres por ruta, y salen repartidos a lo largo de ella. El tamaño del grupo es la
división entera de operativos entre rutas, así que al pasar de 120 vehículos con 30 rutas cambia qué
placa recorre qué ruta.

Es un proyecto Maven aparte del backend, con los mismos gates de calidad. Su única salida es Kafka. La
flota y las rutas las **lee** de Postgres (`vehicle`, `route` y `route_point`) con un usuario que solo
tiene `SELECT` y la conexión en solo lectura (G-WPT-033, opción a). No tiene driver de Redis.

```bash
cd simulator
./mvnw verify                                   # compila y prueba; las de Kafka usan Testcontainers
./mvnw spring-boot:run                          # 100 vehículos, semilla 42, 10 minutos
./mvnw spring-boot:run -Dspring-boot.run.arguments="--simulador.vehiculos=200 --simulador.semilla=7"
```

Variables: `SIMULADOR_DB_PASSWORD` (obligatoria), `SIMULADOR_DB_USER` (por defecto `waypoint_simulador`) y
`SIMULADOR_JDBC_URL` (por defecto `jdbc:postgresql://localhost:15300/waypoint`). El usuario se crea con
`platform/postgres/scripts/usuario-simulador.sql`, después de que el backend arrancó una vez y Liquibase
creó las tablas.

Necesita la plataforma levantada (`../../platform/scripts/up.ps1`), que crea `telemetry.raw` con sus seis
particiones. El contrato del mensaje está en `../contracts/events/telemetry/telemetry.raw.v1.json`.
