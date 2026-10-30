# CLAUDE.md

Guía para Claude Code en este repositorio (backend). El frontend está en el repo separado [atlas-waypoint-frontend](https://github.com/MiguelParra4573/atlas-waypoint-frontend). El plan por fases, los procesos de negocio y los ADR viven centralizados en [`../docs/`](<../docs/INDICE.md>), raíz del workspace, no en este repo: ver `../docs/INDICE.md` para el mapa completo.

## Qué es

Torre de control de flota (proyecto de portafolio): posición en vivo de 50-200 vehículos simulados, entregas y alertas operativas, con acceso por rol. Flujo: simulador -> Kafka -> ingesta/reglas -> Redis (última posición) + Postgres (histórico) -> API WebFlux (REST + SSE) -> React.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `src/` | Un solo servicio Spring Boot 4.1 (Java 21, WebFlux). Ingesta y API separadas por paquetes, no por servicios |
| `simulator/` | Simulador de flota (se construye en Fase 3) |
| `../docs/` | Plan, procesos de negocio, bitácora y ADRs del proyecto; centralizados en la raíz del workspace, ver `../docs/INDICE.md` |
| *(sin compose propio)* | La infra local vive en `../platform/`: Postgres, Redis, Kafka con sus topics, Kafka UI, Prometheus y Grafana |

Paquete base: `com.promethea.atlas.waypoint`, organizado por feature (`fleet`, `delivery`, `telemetry`, `alert`, `security`, `common`); ver `../docs/adr/backend/0003-paquetes-por-feature.md`.

## Comandos

```bash
cp .env.example .env
cd ..\platform ; .\scripts\up.ps1        # Postgres :15300, Redis :15320, Kafka :15310, Kafka UI :15311, Prometheus :15330, Grafana :15331
./mvnw spring-boot:run                     # API en :8080, health en /actuator/health
./mvnw verify                              # build + tests + todos los gates de calidad (necesita Docker: Testcontainers levanta Postgres)
./mvnw spotless:apply                      # formatea (google-java-format AOSP)
git config core.hooksPath .githooks        # una vez por clon: activa los hooks
```

Las convenciones de código y los gates que rompen el build están en `convenciones.md`; el por qué de
cada elección, en `../docs/adr/0004-harness-de-calidad.md`. Dos escapes, solo para el día de un upgrade
y nunca en CI: `-Dcompilacion.fallarPorWarning=false` apaga `-Werror` y `-Dsin-calidad-estricta`
apaga Error Prone y NullAway.

Los puertos de infraestructura están en el bloque **153xx** de este proyecto, para que los cinco proyectos del workspace puedan correr a la vez sin pisarse: la centena identifica el proyecto y las unidades la pieza. La tabla completa está en `../platform/README.md`.

Dentro de la red de contenedores Kafka se alcanza como `kafka:19092`, no por el puerto del host: el listener externo anuncia `localhost:15310` y esa dirección no existe dentro del contenedor.

## Decisiones fijas

- **Estilo arquitectónico: monolito modular con módulos hexagonales.** Un solo artefacto desplegable, módulos por feature con frontera verificada en el build con ArchUnit (Spring Modulith descartado: ver el documento). No microservicios, no Clean completa. La decisión, sus alternativas descartadas, la estructura de capas, las reglas de dependencia y las concesiones están en `../docs/arquitectura.md` (fuente única; documentación local, no se commitea). No duplicar aquí.
- **Migraciones con Liquibase, no Flyway.** Con R2DBC, Liquibase corre por JDBC solo al arrancar. Changelog maestro en `src/main/resources/db/changelog/db.changelog-master.yaml`; cada cambio es un archivo `NNN-descripcion.yaml` en `db/changelog/changes/` y nunca se edita uno ya aplicado (ADR 0002).
- Stack reactivo de punta a punta: WebFlux, R2DBC, reactor-kafka, Redis reactivo. No introducir llamadas bloqueantes en el camino reactivo.
- DTOs separados de las entidades. Errores con `ProblemDetail` (RFC 7807).
- Kafka: clave = `vehicleId` para conservar orden por vehículo. Eventos JSON con `schemaVersion`.
- Seguridad (Fase 2): JWT de acceso de 15 min, refresh en cookie `httpOnly` con rotación, ninguna ruta sin regla explícita.

## Flujo de trabajo

- Una fase = una rama + un PR + un tag. No se avanza sin cumplir el "Hecho cuando" de la fase.
- Al cerrar sesión: entrada nueva en `../docs/bitacora.md` con lo hecho, lo que queda abierto y por dónde retomar, y casillas `[x]` en `../docs/plan.md` solo para lo verificable en el repo. Lo pendiente nunca se borra: queda con `[ ]`.
- Commits convencionales (`feat:`, `fix:`, `chore:`, `docs:`, `test:`...).
- Decisiones de arquitectura en ADRs cortos (una página) en `../docs/adr/backend/` (si son solo de este repo) o `../docs/adr/` (si aplican a los dos repos).
- Pruebas: los `@SpringBootTest` importan `TestcontainersConfiguration` (Postgres real con `@ServiceConnection`); repositorios con Testcontainers, servicios con `StepVerifier`.
- `.env` no se commitea; el contrato de variables vive en `.env.example`.
