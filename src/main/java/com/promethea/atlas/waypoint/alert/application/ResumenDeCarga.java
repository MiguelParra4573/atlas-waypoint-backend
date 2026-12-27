package com.promethea.atlas.waypoint.alert.application;

/** Cuántos días de una carga se dieron de alta, se cambiaron o se dejaron como estaban. */
public record ResumenDeCarga(int created, int updated, int skipped) {}
