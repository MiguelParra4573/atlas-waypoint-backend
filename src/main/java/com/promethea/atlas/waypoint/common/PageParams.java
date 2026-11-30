package com.promethea.atlas.waypoint.common;

public record PageParams(int page, int size) {

    public static final int TAMANO_MAXIMO = 200;

    public PageParams {
        if (page < 0) {
            page = 0;
        }
        if (size < 1) {
            size = 1;
        } else if (size > TAMANO_MAXIMO) {
            size = TAMANO_MAXIMO;
        }
    }

    public long desplazamiento() {
        return (long) page * size;
    }
}
