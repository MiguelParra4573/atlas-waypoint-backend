/**
 * Adaptadores de persistencia de delivery: lo que habla con Postgres por R2DBC.
 *
 * <p><b>Va aqui:</b> las interfaces de Spring Data ({@code *Repository}), las filas anotadas con
 * {@code @Table} cuando el modelo de dominio esta separado de la tabla (como {@code VehicleRow}),
 * los mappers entre fila y dominio, y los adaptadores que implementan los puertos de {@code
 * application}.
 *
 * <p><b>No va aqui:</b> reglas de negocio. Este paquete solo traduce: de dominio a fila, de fila a
 * dominio, y de error de base de datos a error de negocio.
 */
package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;
