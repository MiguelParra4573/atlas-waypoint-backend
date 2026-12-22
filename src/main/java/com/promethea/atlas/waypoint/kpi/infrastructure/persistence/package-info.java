/**
 * Las consultas de los KPIs sobre {@code delivery}, {@code position} y {@code vehicle}, con {@code
 * DatabaseClient} y SQL propio. No usan los repositorios de los otros módulos: ArchUnit no deja
 * entrar a otro módulo salvo por su {@code application}, y los KPIs son una lectura agregada que no
 * le pertenece a ninguno.
 *
 * <p>Fase 6: P16.
 */
package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;
