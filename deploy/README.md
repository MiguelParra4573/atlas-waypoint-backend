# Despliegue en un VPS (Docker Compose + Caddy)

Un solo VPS con Docker. Caddy publica 80/443 y saca los certificados HTTPS solo; el resto queda en la red interna del compose.

## Enrutamiento

- `https://DOMINIO` : frontend (nginx con la SPA).
- `https://api.DOMINIO` : backend. Subdominio y no `/api` porque el backend no tiene prefijo y sus rutas (`/vehicles`, `/alerts`...) chocan con las de la SPA. Al ser del mismo sitio, la cookie `SameSite=Strict` del refresh viaja bien; el CORS del backend ya permite `https://DOMINIO`.
- El frontend recibe `VITE_API_URL=https://api.DOMINIO` **al construir la imagen**: si cambias el dominio, reconstruye (`--build`).
- El stream SSE pasa sin buffer (`flush_interval -1` en el Caddyfile). `/actuator/prometheus` e `/info` no se exponen.

## Pasos

1. **VPS**: Linux con 4 GB de RAM como minimo (Kafka 512 MB, Postgres, Redis y dos JVM). Instala Docker y el plugin compose. Abre 80/tcp, 443/tcp y 443/udp en el firewall.
2. **DNS**: dos registros A (o AAAA) hacia la IP del VPS: `DOMINIO` y `api.DOMINIO`. Sin ellos Caddy no obtiene certificados.
3. **Clonar** los dos repos uno al lado del otro:
   ```bash
   git clone https://github.com/MiguelParra4573/atlas-waypoint-backend
   git clone https://github.com/MiguelParra4573/atlas-waypoint-frontend
   ```
4. **Variables**: `cd atlas-waypoint-backend/deploy && cp .env.example .env` y rellena dominio, correo, contrasenas y `WAYPOINT_JWT_SECRET`. Si el frontend no esta en `../../atlas-waypoint-frontend`, define `FRONTEND_CONTEXT`.
5. **Levantar**:
   ```bash
   docker compose -f compose.prod.yaml up -d --build
   docker compose -f compose.prod.yaml ps
   ```
   El backend crea las tablas con Liquibase en el primer arranque.
6. **Clave del administrador** (nace sin contrasena utilizable; despues del primer arranque del backend):
   ```bash
   docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -f /scripts/cambiar-clave-admin.sql
   ```
   Pide el correo (`admin@waypoint.local`) y la clave de 12 a 72 caracteres.
7. **Semilla de Quito (opcional)**: 100 vehiculos, conductores, rutas y entregas de prueba.
   ```bash
   docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -f /scripts/semilla-quito.sql
   ```
8. **Simulador (opcional, requiere la semilla)**:
   ```bash
   docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -v clave="$SIMULADOR_DB_PASSWORD" -f /scripts/usuario-simulador.sql
   docker compose -f compose.prod.yaml --profile simulador up simulador
   ```
   Corre 10 minutos por defecto y termina.

## Operacion

- Actualizar: `git pull` en ambos repos y `docker compose -f compose.prod.yaml up -d --build`.
- Logs: `docker compose -f compose.prod.yaml logs -f backend`.
- Datos en volumenes (`pgdata`, `redisdata`, `kafkadata`, `caddy_data`): respalda `pgdata` con `pg_dump`.
- `scripts/*.sql` y `init-topics.sh` son copias de `platform/` del workspace local; si cambian alla, actualizalas aqui.
