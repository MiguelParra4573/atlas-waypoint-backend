package com.promethea.atlas.waypoint.common;

/*
CLASE       PageParamsTests (prueba unitaria, sin Spring)
PARA QUÉ    Demuestra que el tope de 200 filas de G-WPT-012 no se puede saltar.
SE USA EN   ./mvnw verify.

PRUEBAS A ESCRIBIR, EN ORDEN
  1. unSizeMayorA200SeRecortaA200: new PageParams(0, 500).size() vale 200.
  2. unSizeMenorA1SeLlevaA1: un size de 0 o negativo da 1.
  3. unaPaginaNegativaSeLlevaACero.
  4. elDesplazamientoEsPaginaPorTamano: página 3 con tamaño 50 da 150.

LISTO CUANDO
  Las cuatro pruebas pasan.

PARA ENTENDER
  Patrón    Prueba de objeto de valor: se construye y se mira, sin dobles.
  Hilos     No aplica.
  Funciones No aplica.
  Evita     Probar el tope solo por HTTP: si falla, aquí se ve en milisegundos y con el motivo.
*/
class PageParamsTests {}
