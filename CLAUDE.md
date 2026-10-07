# CLAUDE.md

Guía para Claude Code en este repositorio (backend). El frontend está en el repo separado [atlas-waypoint-frontend](https://github.com/MiguelParra4573/atlas-waypoint-frontend). El plan completo y el estado por fase están en `docs/Plan Torre de control de flota (portafolio).md`.

## Qué es

Torre de control de flota (proyecto de portafolio): posición en vivo de 50-200 vehículos simulados, entregas y alertas operativas, con acceso por rol. Flujo: simulador -> Kafka -> ingesta/reglas -> Redis (última posición) + Postgres (histórico) -> API WebFlux (REST + SSE) -> React.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `src/` | Un solo servicio Spring Boot 4.1 (Java 21, WebFlux). Ingesta y API separadas por paquetes, no por servicios |
| `simulator/` | Simulador de flota (se construye en Fase 3) |
| `docs/` | Plan y ADRs (`docs/adr/`) |
| `docker-compose.yml` | Infra local: Postgres, Redis, Kafka, Kafka UI |

Paquete base: `com.promethea.atlas.waypoint`, organizado por feature (`fleet`, `delivery`, `telemetry`, `alert`, `security`, `common`); ver `docs/adr/0003-paquetes-por-feature.md`.

## Comandos

```bash
cp .env.example .env
docker compose up -d                       # Postgres :5434, Redis :6379, Kafka :9094, Kafka UI :8088
./mvnw spring-boot:run                     # API en :8080, health en /actuator/health
./mvnw verify                              # build + tests + todos los gates de calidad (necesita Docker: Testcontainers levanta Postgres)
./mvnw spotless:apply                      # formatea (google-java-format AOSP)
git config core.hooksPath .githooks        # una vez por clon: activa los hooks
```

Las convenciones de código y los gates que rompen el build están en `convenciones.md`; el por qué de
cada elección, en `docs/adr/0004-harness-de-calidad.md`. Dos escapes, solo para el día de un upgrade
y nunca en CI: `-Dcompilacion.fallarPorWarning=false` apaga `-Werror` y `-Dsin-calidad-estricta`
apaga Error Prone y NullAway.

Los puertos de Postgres (5434) y Kafka (9094) están remapeados porque 5432/9092 suelen estar ocupados en la máquina del autor.

## Decisiones fijas

- **Migraciones con Liquibase, no Flyway.** Con R2DBC, Liquibase corre por JDBC solo al arrancar. Changelog maestro en `src/main/resources/db/changelog/db.changelog-master.yaml`; cada cambio es un archivo `NNN-descripcion.yaml` en `db/changelog/changes/` y nunca se edita uno ya aplicado (ADR 0002).
- Stack reactivo de punta a punta: WebFlux, R2DBC, reactor-kafka, Redis reactivo. No introducir llamadas bloqueantes en el camino reactivo.
- DTOs separados de las entidades. Errores con `ProblemDetail` (RFC 7807).
- Kafka: clave = `vehicleId` para conservar orden por vehículo. Eventos JSON con `schemaVersion`.
- Seguridad (Fase 2): JWT de acceso de 15 min, refresh en cookie `httpOnly` con rotación, ninguna ruta sin regla explícita.

## Flujo de trabajo

- Una fase = una rama + un PR + un tag. No se avanza sin cumplir el "Hecho cuando" de la fase.
- Commits convencionales (`feat:`, `fix:`, `chore:`, `docs:`, `test:`...).
- Decisiones de arquitectura en ADRs cortos (una página) en `docs/adr/`.
- Pruebas: los `@SpringBootTest` importan `TestcontainersConfiguration` (Postgres real con `@ServiceConnection`); repositorios con Testcontainers, servicios con `StepVerifier`.
- `.env` no se commitea; el contrato de variables vive en `.env.example`.
