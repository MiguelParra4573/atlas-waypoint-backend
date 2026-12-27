"""Recorta el extracto de Ecuador al area de Quito: de unos 126 MB a unos 19 MB.

    python -I recortar.py ecuador.osm.pbf quito.osm.pbf

Los demas scripts leen el recorte, para no cargar en memoria los nodos de todo el pais.
"""

import sys

import osmium

# Distrito Metropolitano de Quito y Ruminahui, con margen: sur, oeste, norte, este.
SUR, OESTE, NORTE, ESTE = -0.60, -79.00, 0.35, -78.20
TIPOS_DE_RELACION = ("boundary", "multipolygon", "restriction")


def dentro(lugar):
    return lugar.valid() and SUR <= lugar.lat <= NORTE and OESTE <= lugar.lon <= ESTE


def recortar(origen, destino):
    vias = set()
    lector = (
        osmium.FileProcessor(origen)
        .with_locations("sparse_mem_array")
        .with_filter(osmium.filter.EmptyTagFilter())
    )
    with osmium.BackReferenceWriter(
        destino, origen, overwrite=True, remove_tags=False, relation_depth=0
    ) as salida:
        for objeto in lector:
            if objeto.is_node():
                if dentro(objeto.location):
                    salida.add(objeto)
            elif objeto.is_way():
                if any(dentro(nodo.location) for nodo in objeto.nodes):
                    salida.add(objeto)
                    vias.add(objeto.id)
            elif objeto.tags.get("type") in TIPOS_DE_RELACION and any(
                miembro.type == "w" and miembro.ref in vias for miembro in objeto.members
            ):
                salida.add(objeto)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    recortar(sys.argv[1], sys.argv[2])
