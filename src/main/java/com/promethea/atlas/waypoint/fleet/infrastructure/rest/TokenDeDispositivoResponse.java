package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

/** El token de ingesta en claro, 32 bytes en base64url. Se devuelve una sola vez. */
public record TokenDeDispositivoResponse(String token) {}
