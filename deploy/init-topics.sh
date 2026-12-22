#!/bin/bash
# Crea los topics de Atlas Waypoint. Idempotente: con --if-not-exists se puede
# correr en cada arranque sin efecto.
#
# Los topics y sus particiones salen de la Fase 3 del plan del portafolio.
#
# IMPORTANTE: la clave de particionado (vehicleId, para conservar el orden por
# vehiculo) NO se configura aca. Un topic no tiene "clave": la pone el productor
# en cada mensaje. No existe ninguna opcion de kafka-topics para eso; buscarla
# es perder el tiempo. El acuerdo vive en backend/CLAUDE.md y en el ADR.
set -euo pipefail

BOOTSTRAP="${KAFKA_BOOTSTRAP:-kafka:19092}"
KT=/opt/kafka/bin/kafka-topics.sh

crear() {
  local nombre="$1" particiones="$2" extra="${3:-}"
  echo "[init-topics] $nombre (particiones: $particiones)"
  # shellcheck disable=SC2086
  "$KT" --bootstrap-server "$BOOTSTRAP" --create --if-not-exists \
        --topic "$nombre" --partitions "$particiones" --replication-factor 1 $extra
}

# Posiciones del simulador. 6 particiones para poder paralelizar el consumidor
# conservando el orden por vehiculo dentro de cada particion.
crear telemetry.raw 6 "--config retention.ms=86400000"

# Dead letter topic: mensajes que agotaron los reintentos. Una sola particion,
# porque se revisa a mano en Kafka UI.
crear telemetry.dlt 1

# Alertas que emiten las reglas (Fase 6).
crear alerts.events 3

# Cambios de estado de las entregas (Fase 6, T01). Clave: vehicleId, o el id de la entrega
# si todavia no tiene vehiculo.
crear deliveries.events 3

echo "[init-topics] estado final:"
"$KT" --bootstrap-server "$BOOTSTRAP" --list
