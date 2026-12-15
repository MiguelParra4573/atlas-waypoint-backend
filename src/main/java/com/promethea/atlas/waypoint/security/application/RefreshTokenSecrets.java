package com.promethea.atlas.waypoint.security.application;

public interface RefreshTokenSecrets {

    String generar();

    String huella(String token);
}
