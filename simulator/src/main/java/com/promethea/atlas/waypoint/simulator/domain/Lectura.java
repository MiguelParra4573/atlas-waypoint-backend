package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Una posición del vehículo tal como la mandaría el GPS. {@code ts} es la hora del dispositivo, y
 * es lo que la ingesta usa para descartar duplicados.
 *
 * @param headingDeg rumbo en grados, de 0 a 360, con 0 al norte y 90 al este
 */
public record Lectura(
        UUID vehicleId, Instant ts, double lat, double lon, double speedKmh, double headingDeg) {}
