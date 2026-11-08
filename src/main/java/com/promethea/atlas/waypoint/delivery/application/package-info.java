/**
 * Casos de uso y puertos de delivery. Paquete {@code @NullMarked}: todo es no-nulo salvo lo que se
 * marque con {@code @Nullable}, y NullAway lo verifica en cada compilacion.
 *
 * <p><b>Va aqui:</b> una clase por caso de uso con nombre de negocio (por ejemplo {@code
 * DeliveryService}), que orquesta el dominio y devuelve {@code Mono} o {@code Flux}; y las
 * interfaces de puerto, que son lo que el caso de uso necesita del exterior (guardar, leer,
 * publicar), sin decir con que tecnologia.
 *
 * <p><b>No va aqui:</b> nada de {@code infrastructure} (ni repositorios de Spring Data, ni
 * controladores, ni DTOs), ni reglas de negocio puras, que van en {@code domain}. Otro modulo entra
 * a delivery solo por este paquete. Lo verifica ArchUnit.
 *
 * <p>Fase 1: planificar y asignar entregas (P05). Fase 6: el ciclo de la entrega (P06), que escribe
 * {@code IDLE} y {@code ACTIVE} del vehiculo.
 */
@NullMarked
package com.promethea.atlas.waypoint.delivery.application;

import org.jspecify.annotations.NullMarked;
