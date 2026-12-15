# Simulador de flota

Proceso P08 de la Fase 3: cada vehículo recorre una ruta y publica su posición en `telemetry.raw` cada 2 a
5 segundos, con ruido controlado y reproducible por semilla: excesos de velocidad, paradas, duplicados y
mensajes desordenados. Al terminar escribe un reporte con lo publicado.

Es un proyecto Maven aparte del backend, con los mismos gates de calidad. Su única salida es Kafka: no
tiene drivers de base de datos ni de Redis.

```bash
cd simulator
./mvnw verify                                   # compila y prueba; las de Kafka usan Testcontainers
./mvnw spring-boot:run                          # 100 vehículos, semilla 42, 10 minutos
./mvnw spring-boot:run -Dspring-boot.run.arguments="--simulador.vehiculos=200 --simulador.semilla=7"
```

Necesita la plataforma levantada (`../../platform/scripts/up.ps1`), que crea `telemetry.raw` con sus seis
particiones. El contrato del mensaje está en `../contracts/events/telemetry/telemetry.raw.v1.json`.
