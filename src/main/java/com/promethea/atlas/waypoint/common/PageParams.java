package com.promethea.atlas.waypoint.common;

/*
CLASE       PageParams (record, common)
PARA QUÉ    Página y tamaño de un listado de maestros, con el tope de 200 filas ya aplicado.
SE USA EN   VehicleController lo arma, y VehicleService y VehicleStore lo reciben. Lo reutilizarán
            los listados de conductores y entregas.
ETAPA       Consultar

PASOS EN ORDEN
  1. Declarar dos componentes: int page e int size.
  2. Declarar la constante pública TAMANO_MAXIMO = 200, que es el tope decidido en G-WPT-012.
  3. En el constructor compacto, llevar page a 0 si viene negativa.
  4. En el mismo constructor, llevar size a 1 si viene menor que 1, y a TAMANO_MAXIMO si viene
     mayor. Recortar en vez de rechazar: un size grande no es un error del cliente.
  5. Escribir desplazamiento(), que devuelve page por size como long.

LISTO CUANDO
  Una prueba demuestra que new PageParams(0, 500).size() vale 200, que un size negativo da 1 y que
  desplazamiento() de la página 3 con tamaño 50 vale 150.

PARA ENTENDER
  Patrón    Objeto de valor: el tope vive en un solo lugar y es imposible construir una página
            que lo viole.
  Hilos     No aplica: es un valor inmutable.
  Funciones No aplica.
  Evita     Repetir el tope en el controlador o en la consulta SQL.
*/
public record PageParams() {}
