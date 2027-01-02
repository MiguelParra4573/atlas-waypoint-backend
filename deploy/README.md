# Despliegue en un VPS (Docker Compose + Caddy)

Un solo VPS con Docker. Caddy publica 80/443 y saca los certificados HTTPS solo; el resto queda en la red interna del compose.

## Enrutamiento

- `https://DOMINIO` : frontend (nginx con la SPA).
- `https://api.DOMINIO` : backend. Subdominio y no `/api` porque el backend no tiene prefijo y sus rutas (`/vehicles`, `/alerts`...) chocan con las de la SPA. Al ser del mismo sitio, la cookie `SameSite=Strict` del refresh viaja bien; el CORS del backend ya permite `https://DOMINIO`.
- El frontend recibe `VITE_API_URL=https://api.DOMINIO` **al construir la imagen**: si cambias el dominio, reconstruye (`--build`).
- El stream SSE pasa sin buffer (`flush_interval -1` en el Caddyfile). `/actuator/prometheus` e `/info` no se exponen.
- IP del cliente (limite de intentos y sesiones abiertas): el backend solo cree `X-Forwarded-For` si viene de Caddy, que tiene IP fija en la red interna (`10.213.0.2`, en `compose.prod.yaml`). Si pones una CDN u otro proxy delante de Caddy, declara sus rangos en `trusted_proxies` del Caddyfile. Si `10.213.0.0/24` ya esta en uso en el servidor, cambia la subred y la IP juntas.
- Actualizar desde un despliegue anterior: la red cambia, asi que antes del `up` ejecuta `docker compose -f compose.prod.yaml down` (los volumenes se conservan).

## Pasos

1. **VPS**: Linux con 4 GB de RAM como minimo (Kafka 512 MB, Postgres, Redis y dos JVM). Instala Docker y el plugin compose. Abre 80/tcp, 443/tcp y 443/udp en el firewall (y los puertos de GPS, ver "GPS de hardware").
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
   Si la base ya tenia la semilla anterior, con rutas en linea recta y geocercas cuadradas, pasala a las
   nuevas con `-f /scripts/actualizar-mapa-quito.sql` y reinicia el simulador. Las dos necesitan
   `datos-mapa-quito.sql` en la misma carpeta; de donde sale esta en [`datos-mapa/`](datos-mapa/README.md).
   Si ya tenia las rutas nuevas, `-f /scripts/semaforos-quito.sql` carga sus semaforos; despues hay que
   repetir `usuario-simulador.sql`, que le da permiso al simulador para leerlos.
   En una base que ya existia, `-f /scripts/zonas-de-ejemplo.sql` crea las zonas de ejemplo que falten
   y pone el proposito de «Quito Norte», «Quito Sur» y «Centro Historico», sin asignar vehiculos.
8. **Lugares del buscador del mapa** (una vez, y al actualizar `datos-mapa/lugares.csv.gz`; unos
   segundos, se puede repetir y no corta las busquedas):
   ```bash
   docker compose -f compose.prod.yaml cp datos-mapa/lugares.csv.gz postgres:/tmp/lugares.csv.gz
   docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -f /scripts/cargar-lugares.sql
   ```
   Sin esta carga `GET /places` responde una lista vacia. El comando para la base local esta en la
   cabecera de `scripts/cargar-lugares.sql`.
9. **Simulador (opcional, requiere la semilla)**:
   ```bash
   docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -v clave="$SIMULADOR_DB_PASSWORD" -f /scripts/usuario-simulador.sql
   docker compose -f compose.prod.yaml --profile simulador up simulador
   ```
   Corre 10 minutos por defecto y termina.

## Operacion

- Actualizar: `git pull` en ambos repos y `docker compose -f compose.prod.yaml up -d --build`.
- Logs: `docker compose -f compose.prod.yaml logs -f backend`.
- Datos en volumenes (`pgdata`, `redisdata`, `kafkadata`, `caddy_data`, `traccardata`): respalda `pgdata` con `pg_dump`.
- `scripts/*.sql` y `init-topics.sh` son copias de `platform/` del workspace local; si cambian alla, actualizalas aqui.

## Motor de rutas OSRM (opcional)

Rutas y tablas de tiempos en carro sobre el mapa de Quito, con OSRM 26.11.0 (algoritmo MLD, tablas de hasta 100 puntos). Está en el profile `rutas`: un `up` normal no lo levanta, y sin él las jornadas se guardan sin trazo y no se pueden confirmar.

1. Genera el recorte `quito.osm.pbf` con [`datos-mapa/recortar.py`](datos-mapa/README.md) y déjalo en `deploy/osrm/` (la carpeta no se versiona).
2. Prepara los datos; repítelo al cambiar de mapa o de versión de OSRM. Con el recorte de 19 MB la extracción llega a unos 600 MB de memoria:
   ```bash
   docker compose -f compose.prod.yaml --profile rutas run --rm osrm osrm-extract -p /opt/car.lua /data/quito.osm.pbf
   docker compose -f compose.prod.yaml --profile rutas run --rm osrm osrm-partition /data/quito.osrm
   docker compose -f compose.prod.yaml --profile rutas run --rm osrm osrm-customize /data/quito.osrm
   ```
3. Sírvelo (responde en `http://osrm:5000` dentro de la red interna):
   ```bash
   docker compose -f compose.prod.yaml --profile rutas up -d osrm
   ```

El servicio usa unos 95 MB en reposo y llegó a 320 MB con 16 tablas de 100×100 a la vez; tiene un límite de 512 MB. Para apagar todo incluido OSRM, añade `--profile rutas` al `down`.

En local se prepara con `platform/scripts/preparar-rutas.ps1` y se sirve en `127.0.0.1:15360`.

## GPS de hardware (Traccar)

El servicio `traccar` (imagen `traccar/traccar:6.18.1`, base H2 en el volumen `traccardata`) habla los protocolos de los equipos y reenvia cada posicion en JSON a `POST http://backend:8080/ingesta/traccar` con la cabecera `X-Waypoint-Secreto` (= `WAYPOINT_TRACCAR_SECRETO` del `.env`; el mismo valor lo valida el backend). La configuracion llega por variables de entorno (`CONFIG_USE_ENVIRONMENT_VARIABLES`), que mandan sobre `traccar/traccar.xml`.

**Puertos** (TCP, abrelos en el firewall del VPS; publica solo los de los protocolos que uses):

| Puerto | Protocolo |
| --- | --- |
| 5027 | Teltonika |
| 5023 | GT06 |
| 5013 | H02 |

Otra marca: publica su puerto en `compose.prod.yaml`, abrelo en el firewall y anade su codigo a `WAYPOINT_GPS_MARCAS_ABIERTAS` (los codigos y puertos estan en `application.properties`, `waypoint.gps.marcas.*`).

La web de Traccar (8082) no se publica en internet y no hace falta para dar de alta equipos. Para diagnosticar: `ssh -L 8082:127.0.0.1:8082 usuario@servidor` y abre `http://localhost:8082`. **El primer usuario que se registre es administrador**.

**Alta de un equipo**

1. En Atlas, pantalla **Dispositivos GPS**: registra el IMEI y asignalo a un vehiculo.
2. En la misma pantalla, **Conectar dispositivo** muestra el servidor, el puerto y la lista de seguridad. Traccar da de alta solo el equipo con su primer mensaje; Atlas descarta los que no tenga registrados.
3. Configura el equipo (SMS o software del fabricante): APN del operador de la SIM, servidor `DOMINIO` (o la IP del VPS), el puerto de su protocolo y el intervalo de reporte (30 s en movimiento es un buen punto de partida).
4. Verifica con **Probar conexion** en esa pantalla. Si no llega nada: `docker compose -f compose.prod.yaml logs -f traccar` (conexion del equipo y reenvio sin errores), la metrica `ingesta_http_total` del backend sube (desde la red interna; `/actuator/prometheus` no sale por Caddy) y el vehiculo se mueve en la torre.

## Celular con Traccar Client

Instala Traccar Client (Android/iOS) y configura:

- **Identificador**: el generado en Atlas al registrar el dispositivo del celular.
- **URL del servidor**: `https://api.DOMINIO/ingesta/osmand?token=TOKEN` con el token que da Atlas. Va directo al backend por HTTPS (Caddy), sin pasar por Traccar.
- Frecuencia: 30 s; activa el servicio.

## A verificar

- La documentacion oficial de Traccar no describe `forward.enable`/`forward.json`: en la version actual el formato se elige con `forward.type=json`. El formato exacto del valor de `forward.header` (`Nombre: valor`) y el puerto 5055 de OsmAnd no estan en la doc consultada; comprueba con una posicion de prueba (el log de Traccar muestra el error si el backend responde 401).
- La version `6.18.1` es la que cita la doc de Docker; confirma que existe el tag al hacer `pull`.
