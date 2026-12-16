/**
 * La salida del simulador: el adaptador que publica en {@code telemetry.raw}, el evento con su
 * {@code schemaVersion} y la comprobación del topic al arrancar. Es el único paquete que sabe que
 * la cola es Kafka.
 *
 * <p>Fase 3: P08.
 */
package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;
