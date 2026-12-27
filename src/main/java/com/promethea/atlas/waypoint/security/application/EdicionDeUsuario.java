package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;

/**
 * El usuario como quedó tras editarlo.
 *
 * @param cambioDeRol si la edición le cambió el rol: la auditoría la distingue
 */
public record EdicionDeUsuario(AppUser usuario, boolean cambioDeRol) {}
