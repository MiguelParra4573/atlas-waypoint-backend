# Atlas Waypoint — Backend

Torre de control de flota: posición en vivo de los vehículos, alertas operativas y seguimiento de entregas, con acceso por rol. Es un proyecto de portafolio; la flota es simulada.

## Qué problema resuelve

Una operación de reparto sin visibilidad pierde tiempo en tres sitios: no sabe dónde está cada vehículo, se entera tarde de que uno se detuvo, se salió de su zona o perdió señal, y descubre las entregas retrasadas cuando el cliente ya reclamó. Atlas Waypoint muestra la flota en un mapa con latencia de segundos, evalúa reglas sobre cada posición y avisa de lo anómalo mientras se puede actuar. El objetivo de negocio es reducir tiempos muertos y entregas tarde.

Frontend (React + TypeScript): [atlas-waypoint-frontend](https://github.com/MiguelParra4573/atlas-waypoint-frontend).

Demo pública: próximamente.

## Arquitectura

Monolito modular con módulos hexagonales (dominio, aplicación e infraestructura por feature), con las fronteras verificadas en el build con ArchUnit. Un solo artefacto desplegable.

```mermaid
flowchart LR
    SIM[Simulador de flota] -->|telemetry.raw| K1[(Kafka)]
    K1 --> ING[Ingesta en lotes de 200 ms]
    ING --> PG[(Postgres: position)]
    ING --> RD[(Redis: última posición)]
    ING --> REG[Reglas de alerta]
    REG --> OB[Outbox]
    ENT[Ciclo de la entrega] --> OB
    OB -->|alerts.events / deliveries.events| K2[(Kafka)]
    K2 --> SINK[Sink SSE]
    RD --> API[API REST]
    PG --> API
    API --> FE[React]
    SINK -->|GET /fleet/stream| FE
```

Módulos: `fleet`, `delivery`, `telemetry`, `alert`, `kpi`, `security` y `common`.

## Stack y por qué

- **Spring Boot 4 con WebFlux (Java 21):** muchas conexiones SSE abiertas y E/S constante; el modelo reactivo evita un hilo por cliente.
- **R2DBC + Liquibase:** acceso a Postgres sin bloqueo; Liquibase corre por JDBC solo al arrancar y versiona cada cambio del esquema.
- **Kafka:** desacopla al simulador de la ingesta, conserva el orden por vehículo (clave `vehicleId`) y permite reprocesar.
- **Redis:** última posición por vehículo con escritura condicional atómica en Lua (un mensaje tardío no retrocede la posición), estado de ventanas de las reglas, caché de KPIs y límite de peticiones. Postgres sigue siendo la fuente de verdad: Redis se reconstruye desde `position`.
- **Postgres:** histórico de posiciones, maestros, alertas, entregas y auditoría.
- **JWT de acceso de 15 min + refresh rotado en cookie `httpOnly`:** un solo emisor, simple y suficiente.

## Funcionalidades

- **Torre en vivo:** snapshot de la flota más stream SSE de posiciones y eventos.
- **Cinco reglas de alerta** (`SPEEDING`, `GEOFENCE_EXIT`, `LONG_STOP`, `NO_SIGNAL`, `DELIVERY_DELAYED`) con cierre automático cuando la condición desaparece y reglas editables desde configuración.
- **Ciclo de la entrega:** `PENDING`, `IN_TRANSIT`, `DELIVERED` y `DELAYED`, con eventos vía outbox.
- **KPIs del día** con caché corta.
- **Configuración completa:** vehículos, conductores, tipos, dispositivos GPS, zonas, geocercas, puntos de entrega, centros, entregas, plantillas de ventana, reglas de alerta, usuarios y roles.
- **Validación ecuatoriana** en el backend: placa, cédula, IMEI y coordenadas dentro de Ecuador.
- **Auditoría** de los cambios, **roles y permisos**, **cambio de contraseña obligatorio** en el primer acceso y **rate limiting** (ventana fija con script Lua en Redis; responde 429 `RATE_LIMITED` en login, en el cambio de contraseña y en la apertura del stream).

## Calidad

- Error Prone + NullAway con `-Werror`: cualquier warning de compilación rompe el build.
- ArchUnit: reglas de dependencia entre capas y módulos.
- JaCoCo con umbrales mínimos de cobertura de línea y rama.
- Testcontainers: repositorios, Redis y Kafka contra servicios reales, no simulados.
- Prueba de punta a punta de la telemetría (Kafka a Redis/Postgres).
- Más de 900 pruebas (142 clases de prueba), todas dentro de `./mvnw verify`.

## Resultados de carga

Corrida del 2026-12-22 en un portátil de desarrollo (Windows 11, 16 GB, Podman con Postgres 17, Redis y Kafka, backend por `spring-boot:run`, todo compartiendo la misma máquina). Simulador con 500 vehículos (una lectura cada 2 a 5 s por vehículo) y 20 clientes SSE concurrentes durante 300 s, más un `GET /fleet/snapshot` por segundo. El límite de peticiones se apagó solo para la corrida.

| Medida | Valor |
| --- | --- |
| Vehículos con posición ingerida | 500 de 500 (47 076 posiciones en la ventana) |
| Eventos `position` entregados | 837 200 (2 791 por segundo entre los 20 clientes) |
| Latencia del stream p50 / p95 / p99 / máx. | 0,90 s / 1,20 s / 1,41 s / 6,10 s |
| Eventos bajo 1 s | 71,8 % |
| `GET /fleet/snapshot` p50 / p95 | 113 ms / 204 ms |
| Lag del consumidor de `telemetry.raw` | 0 en todas las particiones al terminar |
| Errores de clientes, mensajes en la DLT, errores de Redis | 0 |

La latencia es de punta a punta (hora de la lectura en el dispositivo simulado hasta su llegada al cliente) y la domina la ventana de lote de la ingesta (200 ms) más la máquina compartida. Para bajarla: ventana de 100 ms, menor `linger.ms` en el simulador, caché de 1 s del snapshot y una máquina dedicada.

## Cómo correrlo en local

Requisitos: Java 21 y Docker (los tests usan Testcontainers). El servicio necesita Postgres, Redis y Kafka; la infraestructura local de desarrollo no está en este repo.

Opción rápida, todo de una vez (backend, frontend, Postgres, Redis, Kafka y Caddy) con un `.env`:

```bash
cd deploy
cp .env.example .env     # rellena dominio, contraseñas y WAYPOINT_JWT_SECRET
docker compose -f compose.prod.yaml up -d --build
```

Opción con tu propio Postgres, Redis y Kafka:

```bash
cp .env.example .env     # apunta a tus servicios
./mvnw spring-boot:run   # API en :8080
curl localhost:8080/actuator/health   # {"status":"UP"}
```

Pruebas y gates de calidad:

```bash
./mvnw verify
git config core.hooksPath .githooks   # una vez por clon: hooks de formato y de commit
```

Despliegue en un VPS con Docker Compose y Caddy: [deploy/README.md](deploy/README.md). Convenciones de código: [convenciones.md](convenciones.md).

## Trade-offs y qué haría distinto

- **Monolito modular, no microservicios:** para cientos de vehículos y un desarrollador, los microservicios solo añadirían despliegues y contratos. Costo: ingesta y API comparten proceso y no escalan por separado; la ingesta sería lo primero en salir.
- **Outbox para alertas y entregas:** evita que la base y Kafka diverjan, a cambio de una tabla, un relé y entrega al menos una vez. La telemetría no lo usa por su volumen.
- **Barridos periódicos para `NO_SIGNAL` y `DELIVERY_DELAYED`:** la ausencia de señal no genera evento, y las notificaciones de expiración de Redis no son fiables. Costo: latencia de hasta un intervalo.
- **Ray casting en memoria, sin PostGIS:** suficiente para pocas geocercas poligonales; no escala a miles ni da índices espaciales.
- **Tabla `position` sin particionar:** deuda conocida. Lo haría antes de una simulación continua, con particionado mensual y purga.
- **Un solo nodo del sink SSE:** con dos instancias un cliente solo vería los eventos de la que consumió el mensaje; escalar pediría un bus compartido.
- **JWT HS256 con secreto compartido:** válido con un solo emisor; con un segundo servicio pasaría a clave asimétrica.
- **Validaciones duplicadas en front y back:** el backend es la barrera real y el front mejora la experiencia, pero las reglas pueden divergir; lo ideal sería generarlas desde una fuente única.
