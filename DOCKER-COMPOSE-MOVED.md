# El docker-compose.yml se movio

La infraestructura local de Atlas Waypoint vive ahora en `../platform/`, hermana
de `backend/` y `frontend/`, porque sirve a los dos repos y no se versiona en
ninguno. Incluye Postgres, Redis, Kafka con sus topics ya creados, Kafka UI,
Prometheus y Grafana.

```powershell
cd ..\platform
.\scripts\up.ps1 -Consoles
```

Los puertos cambiaron al bloque 153xx del proyecto, para que los cinco proyectos
del workspace puedan convivir:

| Pieza | Antes | Ahora |
|---|---|---|
| Postgres | 5434 | 15300 |
| Kafka | 9094 | 15310 |
| Kafka UI | 8088 | 15311 |
| Redis | 6379 | 15320 |
| Prometheus | — | 15330 |
| Grafana | — | 15331 |
| Dev server del frontend | 5173 | 15373 |

El backend sigue en 8080. La tabla completa y los avisos estan en
`../platform/README.md`.
