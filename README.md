# Atlas Waypoint — Backend

Torre de control de flota: posición en vivo de 50 a 200 vehículos simulados, estado de entregas y alertas operativas, con acceso por rol.

Stack: Spring Boot 4 (WebFlux, Java 21) · R2DBC · Liquibase · Kafka · Redis · Postgres. El frontend (React + TypeScript) vive en [atlas-waypoint-frontend](https://github.com/MiguelParra4573/atlas-waypoint-frontend). Plan completo en `../docs/plan.md`, raíz del workspace (no se sube a este repo).

## Estructura

Sugerencia de disposición local: una carpeta `atlas-waypoint/` con este repo en `backend/` y el frontend clonado en `frontend/`.

| Ruta | Contenido |
| --- | --- |
| `src/` | Servicio Spring Boot (API, ingesta y reglas) |
| `simulator/` | Simulador de flota (Fase 3) |
| *(ninguna; ver `../docs/` del workspace)* | Plan, procesos de negocio y ADRs; no se sube a este repo |
| *(sin compose propio)* | La infra local vive en `../platform/`: Postgres, Redis, Kafka (KRaft) con sus topics, Kafka UI, Prometheus y Grafana |

## Cómo levantar el entorno

Requisitos: Java 21 y Docker (también para los tests, que usan Testcontainers).

```bash
cp .env.example .env
cd ..\platform ; .\scripts\up.ps1   # Postgres :15300, Redis :15320, Kafka :15310, Kafka UI :15311, Grafana :15331
./mvnw spring-boot:run
curl localhost:8080/actuator/health   # {"status":"UP"}
```

## Tests

```bash
./mvnw verify
```

## Puesta a punto tras clonar

```bash
git config core.hooksPath .githooks                     # hooks de formato y de commit
git config blame.ignoreRevsFile .git-blame-ignore-revs   # saca el reformateo del blame
```

Commits convencionales (`feat:`, `fix:`, `chore:`...), validados por `.githooks/commit-msg`. Una fase
= una rama + un PR + un tag.

Las convenciones de código y los gates que rompen el build están en [convenciones.md](convenciones.md);
el por qué de cada elección, en `../docs/adr/0004-harness-de-calidad.md` (raíz del workspace).
