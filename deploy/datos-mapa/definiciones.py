"""Que rutas y que zonas se generan. Es lo unico que hay que editar para cambiarlas.

Una parada de ruta es un par («por esta calle», «a la altura de esta otra»), con los nombres tal
como estan en OpenStreetMap, o el nombre de uno de los PUNTOS de entrega. El circuito pasa por
todas en orden y vuelve a la primera por el camino mas rapido que permitan los sentidos.
"""

# Los ocho puntos de `location` de semilla-quito.sql: latitud, longitud y radio en metros.
PUNTOS = {
    "Quicentro": (-0.1766, -78.4797, 150),
    "El Recreo": (-0.2531, -78.5206, 150),
    "La Carolina": (-0.1826, -78.4847, 250),
    "Cumbayá": (-0.2030, -78.4400, 150),
    "Carcelén": (-0.0900, -78.4730, 150),
    "Quitumbe": (-0.2940, -78.5430, 150),
    "La Mariscal": (-0.2020, -78.4900, 120),
    "El Inca": (-0.1470, -78.4800, 250),
}

DIEZ, AMAZONAS, SEIS = "Avenida 10 de Agosto", "Avenida Río Amazonas", "Avenida 6 de Diciembre"
SHYRIS, ELOY, PRENSA = "Avenida de los Shyris", "Avenida General Eloy Alfaro", "Avenida de la Prensa"
OCCIDENTAL, GALO = "Avenida Mariscal Sucre", "Avenida Galo Plaza Lasso"
CEPEDA, AUDIENCIA = "Avenida Diego Vasquez de Cepeda", "Avenida Real Audiencia de Quito"
AMERICA, NNUU, COLON = "Avenida América", "Avenida Naciones Unidas", "Avenida Cristóbal Colón"
VILLARROEL, RIO_COCA, EL_INCA = "Avenida Gaspar de Villarroel", "Avenida Río Coca", "Avenida El Inca"
MALDONADO, HUGO_ORTIZ = "Avenida Pedro Vicente Maldonado", "Avenida Teniente Hugo Ortiz"
QUITUMBE_NAN, RUMICHACA = "Avenida Quitumbe Ñan", "Avenida Rumichaca Ñan"
CONDOR, MORAN, ANGULO = "Avenida Condor Ñan", "Avenida Morán Valverde", "Avenida Alonso de Angulo"
BOLIVAR, GUAYASAMIN, VIVA = "Avenida Simón Bolívar", "Avenida Oswaldo Guayasamín", "Ruta Viva"
NORTE, RUMINAHUI = "Avenida Panamericana Norte", "Avenida General Rumiñahui"

# (nombre, zona que no puede dejar o None, descripcion, paradas). El simulador reparte los
# vehiculos por orden de nombre, de tres en tres: PBA-0001 a 0030 van a las rutas 01 a 10 y tienen
# asignada «Quito Norte»; PBA-0031 a 0060, a las rutas 11 a 20 y «Quito Sur». Por eso el orden importa.
RUTAS = [
    ("Quito Ruta 01", "Quito Norte", "10 de Agosto y América",
     [(DIEZ, COLON), (DIEZ, NNUU), (PRENSA, "Avenida La Florida"), (AMERICA, "Mañosca"), (AMERICA, "Avenida la Gasca")]),
    ("Quito Ruta 02", "Quito Norte", "Amazonas y La Mariscal",
     ["La Mariscal", (AMAZONAS, NNUU), (AMAZONAS, EL_INCA), (DIEZ, VILLARROEL), (DIEZ, "Avenida Mariana de Jesús")]),
    ("Quito Ruta 03", "Quito Norte", "El Inca y La Carolina",
     ["El Inca", (SEIS, RIO_COCA), (SHYRIS, "Avenida Portugal"), (AMAZONAS, "Avenida Atahualpa"), (AMAZONAS, RIO_COCA)]),
    ("Quito Ruta 04", "Quito Norte", "Occidental, de La Gasca a Cotocollao",
     [(OCCIDENTAL, "Mañosca"), (OCCIDENTAL, "Flavio Alfaro"), (PRENSA, "Avenida del Maestro"), (PRENSA, "Avenida Emperador Carlos V")]),
    ("Quito Ruta 05", "Quito Norte", "El Condado y Ponceano",
     [(OCCIDENTAL, "Avenida Bernardo de Legarda"), (OCCIDENTAL, CEPEDA), (AUDIENCIA, "De los Eucaliptos"), (PRENSA, "Avenida Luis Tufiño")]),
    ("Quito Ruta 06", "Quito Norte", "6 de Diciembre",
     [(SEIS, COLON), (SEIS, NNUU), (SEIS, "Avenida Juan Molineros"), (GALO, "Capitán Ramón Borja"), (DIEZ, "Avenida Atahualpa")]),
    ("Quito Ruta 07", "Quito Norte", "Carcelén y Galo Plaza",
     ["Carcelén", (GALO, "Juan de Selis"), (GALO, "Avenida Luis Tufiño"), (AUDIENCIA, "Fray Leonardo Murialdo"), (CEPEDA, "Bellavista")]),
    ("Quito Ruta 08", "Quito Norte", "Eloy Alfaro",
     [(ELOY, "Avenida de la República"), (ELOY, "Avenida de los Granados"), (ELOY, "De los Pinos"), (GALO, "De los Pinos"), (SEIS, EL_INCA)]),
    ("Quito Ruta 09", "Quito Norte", "Quicentro y Shyris",
     ["Quicentro", (SHYRIS, VILLARROEL), (SEIS, EL_INCA), (AMAZONAS, EL_INCA), (AMAZONAS, "Avenida de la República"), (ELOY, SHYRIS)]),
    ("Quito Ruta 10", "Quito Norte", "La Prensa y Parque Bicentenario",
     [(PRENSA, "Avenida La Florida"), (PRENSA, CEPEDA), (GALO, "Bellavista"), (GALO, "Isaac Albéniz"), (DIEZ, "Avenida de la República")]),
    ("Quito Ruta 11", "Quito Sur", "Maldonado, de El Recreo a Quitumbe",
     ["El Recreo", (MALDONADO, "Cusubamba"), (MALDONADO, CONDOR), "Quitumbe", (MORAN, QUITUMBE_NAN)]),
    ("Quito Ruta 12", "Quito Sur", "Mariscal Sucre, de La Magdalena a Chillogallo",
     [(OCCIDENTAL, "Avenida Rodrigo de Chávez"), (OCCIDENTAL, ANGULO), (OCCIDENTAL, "Matilde Álvarez"), (HUGO_ORTIZ, "Avenida Solanda")]),
    ("Quito Ruta 13", "Quito Sur", "Teniente Hugo Ortiz y Solanda",
     [(HUGO_ORTIZ, "Balzar"), (HUGO_ORTIZ, "Moromoro"), (MALDONADO, "Ayapamba"), (MALDONADO, "Pujilí")]),
    ("Quito Ruta 14", "Quito Sur", "Quitumbe Ñan y Guamaní",
     ["Quitumbe", (QUITUMBE_NAN, CONDOR), (QUITUMBE_NAN, "S48"), (MALDONADO, "Avenida Leonidas Dubles"), (MALDONADO, "La Cocha")]),
    ("Quito Ruta 15", "Quito Sur", "Solanda y La Mena",
     [("Ajavi", HUGO_ORTIZ), ("Ajavi", OCCIDENTAL), (OCCIDENTAL, "Tabiazo"), (MORAN, OCCIDENTAL), (MORAN, QUITUMBE_NAN)]),
    ("Quito Ruta 16", "Quito Sur", "Chimbacalle y La Villaflora",
     [("Avenida Napo", MALDONADO), ("Avenida Napo", "Avenida Alpahuasi"), (MALDONADO, "Pedro de Alfaro"), "El Recreo", (MALDONADO, "Joaquín Gutiérrez")]),
    ("Quito Ruta 17", "Quito Sur", "Chillogallo y La Ecuatoriana",
     [(OCCIDENTAL, MORAN), (OCCIDENTAL, "Avenida La Ecuatoriana"), (OCCIDENTAL, "S48"), (QUITUMBE_NAN, "Guayanay Ñan"), (MORAN, RUMICHACA)]),
    ("Quito Ruta 18", "Quito Sur", "La Magdalena y El Pintado",
     [(ANGULO, MALDONADO), (ANGULO, OCCIDENTAL), (OCCIDENTAL, HUGO_ORTIZ), (OCCIDENTAL, "Avenida Rodrigo de Chávez"), (MALDONADO, "Pedro de Alfaro")]),
    ("Quito Ruta 19", "Quito Sur", "Guamaní y Turubamba",
     [(MALDONADO, "Avenida Condor Ñan"), (MALDONADO, "S60"), (MALDONADO, "S47D"), (OCCIDENTAL, "Leopoldo Chávez"), (OCCIDENTAL, CONDOR)]),
    ("Quito Ruta 20", "Quito Sur", "Pérez Bustamante y La Argelia",
     [("Avenida Gonzalo Perez Bustamante", MORAN), ("Avenida Gonzalo Perez Bustamante", BOLIVAR), (MALDONADO, "Pusir"), (MALDONADO, "21 de Agosto")]),
    ("Quito Ruta 21", None, "Quicentro, Cumbayá y Tumbaco por la Interoceánica",
     ["Quicentro", (GUAYASAMIN, "Avenida de los Conquistadores"), "Cumbayá", (GUAYASAMIN, "Guayaquil"), (VIVA, "Avenida Universitaria"), (ELOY, "Avenida Portugal")]),
    ("Quito Ruta 22", None, "La Carolina y Quitumbe, de norte a sur",
     [(AMAZONAS, "Avenida Atahualpa"), (DIEZ, COLON), (MALDONADO, "Pedro de Alfaro"), "Quitumbe", (OCCIDENTAL, ANGULO), (OCCIDENTAL, "Avenida la Gasca")]),
    ("Quito Ruta 23", None, "Simón Bolívar, de Carcelén a La Forestal",
     ["Carcelén", (NORTE, "Avenida de las Palmeras"), (BOLIVAR, "Redondel de Zámbiza"), (BOLIVAR, "Los Incas"), (BOLIVAR, "Redondel del Ciclista")]),
    ("Quito Ruta 24", None, "Cumbayá y Lumbisí",
     ["Cumbayá", ("Avenida Pampite", GUAYASAMIN), (GUAYASAMIN, "Avenida 2 de Agosto"), (VIVA, "De los Claveles")]),
    ("Quito Ruta 25", None, "Tumbaco y Puembo",
     [(GUAYASAMIN, "Eloy Alfaro"), (GUAYASAMIN, "Francisco Garcia"), (GUAYASAMIN, "Julio Tobar Garcia"), (VIVA, "Avenida Universitaria"), (VIVA, "Gaspar de Carvajal")]),
    ("Quito Ruta 26", None, "Calderón y Carapungo",
     [(NORTE, "Avenida Capitán Giovanni Calles Lascano"), ("Avenida Capitán Giovanni Calles Lascano", "Avenida Cacha"), (NORTE, "Carapungo"), (NORTE, "Calixto Muzo"), (NORTE, "Avenida Padre Luis Vaccari")]),
    ("Quito Ruta 27", None, "Centro Histórico y La Mariscal",
     ["La Mariscal", (DIEZ, "Avenida Patria"), ("Avenida Pichincha", DIEZ), ("Vicente Rocafuerte", MALDONADO), ("Avenida 24 de Mayo", OCCIDENTAL), (AMERICA, "Avenida Universitaria")]),
    ("Quito Ruta 28", None, "Valle de los Chillos",
     [("Autopista General Rumiñahui", "Avenida Pichincha"), (RUMINAHUI, "Avenida Ilaló"), (RUMINAHUI, "Santa Clara"), ("Avenida Ilaló", "Avenida Mariana de Jesús"), (RUMINAHUI, "Otto Arosemena Gomez")]),
    ("Quito Ruta 29", None, "Los Granados, Nayón y El Inca",
     [("Avenida de los Granados", ELOY), (BOLIVAR, "Avenida de los Conquistadores"), (ELOY, "Avenida Portugal"), (SEIS, EL_INCA), "El Inca"]),
    ("Quito Ruta 30", None, "Carcelén, Pomasqui y Calderón",
     ["Carcelén", ("Avenida Manuel Córdova Galarza", "Marieta de Veintimilla"), (OCCIDENTAL, CEPEDA), (NORTE, "Carapungo"), (GALO, "Vicente Duque")]),
]  # fmt: skip

PARROQUIAS_DEL_NORTE = [
    "Belisario Quevedo", "Carcelén", "Cochapamba", "Comite del Pueblo", "Cotocollao", "El Condado",
    "Iñaquito", "Jipijapa", "Kennedy", "La Concepción", "Mariscal Sucre", "Ponceano", "Rumipamba",
    "San Isidro del Inca",
]  # fmt: skip
PARROQUIAS_DEL_SUR = [
    "Chilibulo", "Chillogallo", "Chimbacalle", "Guamaní", "La Argelia", "La Ecuatoriana",
    "La Ferroviaria", "La Magdalena", "La Mena", "Puengasí", "Quitumbe", "San Bartolo", "Solanda",
    "Turubamba",
]  # fmt: skip

# (nombre, proposito, limite en km/h o None, forma, origen del contorno). Formas:
#   ("parroquias", nivel, nombres)          union de limites administrativos
#   ("predio", nombre, metros)              el poligono de un lugar, ensanchado esos metros
#   ("manzana", calles, punto de adentro)   el contorno que dibujan esas calles, ensanchado
#   ("corredor", calle, desde, hasta)       un tramo de via y su franja lateral
ZONAS = [
    ("Quito Norte", "DELIVERY", 50, ("parroquias", "9", PARROQUIAS_DEL_NORTE), "14 parroquias urbanas del norte"),
    ("Quito Sur", "DELIVERY", 50, ("parroquias", "9", PARROQUIAS_DEL_SUR), "14 parroquias urbanas del sur"),
    ("Centro Histórico", "SLOW_ZONE", 30, ("parroquias", "9", ["Centro Histórico"]), "Parroquia Centro Histórico"),
    ("Reparto La Mariscal", "DELIVERY", 50, ("parroquias", "9", ["Mariscal Sucre"]), "Parroquia Mariscal Sucre"),
    ("Reparto Iñaquito", "DELIVERY", 50, ("parroquias", "9", ["Iñaquito"]), "Parroquia Iñaquito"),
    ("Reparto Cumbayá", "DELIVERY", 50, ("parroquias", "8", ["Cumbaya"]), "Parroquia Cumbayá"),
    ("Entorno escolar Colegio Mejía", "SLOW_ZONE", 30,
     ("manzana", ["Luis Vargas", "Antonio Ante", "Venezuela", "José Riofrío"], (-0.2117, -78.5050)),
     "Calles Vargas, Antonio Ante, Venezuela y José Riofrío"),
    ("Entorno Hospital Eugenio Espejo", "SLOW_ZONE", 30,
     ("predio", "Hospital Eugenio Espejo", 40), "Predio del hospital y las calles que lo bordean"),
    ("Riesgo de ejemplo (zona ficticia)", "RISK", None,
     ("corredor", VIVA, (-0.2125, -78.4480), (-0.2180, -78.4290)),
     "Franja de un tramo de la Ruta Viva, sin barrios; el riesgo es inventado"),
    ("Patio Terminal Carcelén", "DEPOT", 20, ("predio", "Terminal Terrestre Carcelen", 0), "Predio de la terminal"),
    ("Parque Bicentenario", "OTHER", None, ("predio", "Parque Bicentenario", 0), "Predio del parque"),
]  # fmt: skip
