package com.promethea.atlas.waypoint.simulator.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Dónde va un vehículo sobre su ruta, y cómo avanza unos metros por ella.
 *
 * <p>Al llegar al último punto vuelve por la misma ruta en sentido contrario: con A, B, C recorre
 * A, B, C, B, A y empieza de nuevo. Si saltara al primer punto, la lectura siguiente mostraría un
 * viaje de kilómetros en tres segundos.
 */
public class Recorrido {

    private static final double RADIO_TIERRA_METROS = 6_371_000;

    private final List<PuntoDeRuta> circuito;
    private int tramo;
    private double metrosEnTramo;
    private PuntoDeRuta posicion;
    private double rumbo;

    public Recorrido(Ruta ruta) {
        List<PuntoDeRuta> ida = ruta.puntos();
        List<PuntoDeRuta> vuelta = new ArrayList<>(ida.subList(0, ida.size() - 1));
        Collections.reverse(vuelta);
        List<PuntoDeRuta> completo = new ArrayList<>(ida);
        completo.addAll(vuelta);
        this.circuito = List.copyOf(completo);
        this.posicion = circuito.get(0);
        this.rumbo = rumboGrados(circuito.get(0), circuito.get(1));
    }

    /** Fórmula de haversine: la distancia sobre la superficie de la Tierra. */
    static double distanciaMetros(PuntoDeRuta a, PuntoDeRuta b) {
        double latA = Math.toRadians(a.lat());
        double latB = Math.toRadians(b.lat());
        double dLat = latB - latA;
        double dLon = Math.toRadians(b.lon() - a.lon());
        double h =
                Math.pow(Math.sin(dLat / 2), 2)
                        + Math.cos(latA) * Math.cos(latB) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RADIO_TIERRA_METROS * Math.asin(Math.sqrt(h));
    }

    /** De 0 a 360: 0 es norte y 90 es este. */
    static double rumboGrados(PuntoDeRuta a, PuntoDeRuta b) {
        double latA = Math.toRadians(a.lat());
        double latB = Math.toRadians(b.lat());
        double dLon = Math.toRadians(b.lon() - a.lon());
        double y = Math.sin(dLon) * Math.cos(latB);
        double x =
                Math.cos(latA) * Math.sin(latB) - Math.sin(latA) * Math.cos(latB) * Math.cos(dLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    /** Con 0 metros la posición no cambia: así se ve una parada. */
    public void avanzar(double metros) {
        metrosEnTramo += metros;
        double largo = largoDelTramo();
        while (metrosEnTramo >= largo && largo > 0) {
            metrosEnTramo -= largo;
            tramo = (tramo + 1) % (circuito.size() - 1);
            largo = largoDelTramo();
        }
        PuntoDeRuta inicio = circuito.get(tramo);
        PuntoDeRuta fin = circuito.get(tramo + 1);
        double fraccion = largo > 0 ? metrosEnTramo / largo : 0;
        posicion =
                new PuntoDeRuta(
                        inicio.lat() + (fin.lat() - inicio.lat()) * fraccion,
                        inicio.lon() + (fin.lon() - inicio.lon()) * fraccion);
        rumbo = rumboGrados(inicio, fin);
    }

    public PuntoDeRuta posicion() {
        return posicion;
    }

    public double rumbo() {
        return rumbo;
    }

    private double largoDelTramo() {
        return distanciaMetros(circuito.get(tramo), circuito.get(tramo + 1));
    }
}
