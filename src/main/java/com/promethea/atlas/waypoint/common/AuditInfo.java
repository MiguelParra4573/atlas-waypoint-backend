package com.promethea.atlas.waypoint.common;

/*
CLASE       AuditInfo (record, objeto de valor, common)
PARA QUÉ    Agrupa las cuatro columnas de auditoría de una fila: quién y cuándo creó, quién y cuándo
            cambió.
SE USA EN   Las entidades de dominio, empezando por fleet.domain.Vehicle, y los mappers que las
            convierten desde y hacia su fila.

PASOS EN ORDEN
  1. Declarar cuatro componentes, los cuatro anotados @Nullable: OffsetDateTime createdAt,
     UUID createdBy, OffsetDateTime updatedAt y UUID updatedBy.
  2. Escribir la fábrica estática vacia(), con los cuatro nulos: es la de una entidad que todavía
     no se guardó.

LISTO CUANDO
  VehicleMapper copia los cuatro valores de VehicleRow a AuditInfo y de vuelta, y al editar un
  vehículo la columna created_at conserva su valor original.

PARA ENTENDER
  Patrón    Objeto de valor: cuatro campos que siempre viajan juntos se vuelven un solo tipo. Es la
            respuesta a un constructor de nueve parámetros: agrupar lo que va junto.
  Hilos     No aplica: es un valor inmutable.
  Funciones No aplica.
  Evita     Rellenar estas fechas desde el dominio: las pone la auditoría de Spring Data al
            guardar la fila. Evita también perderlas al convertir: si el mapper deja createdAt
            nulo, el UPDATE intenta escribir null en una columna que no lo admite.
*/
public record AuditInfo() {}
