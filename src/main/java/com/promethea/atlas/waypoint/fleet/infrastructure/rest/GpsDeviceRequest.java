package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.Imei;
import com.promethea.atlas.waypoint.common.validacion.Imeis;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Alta o edición de dispositivo GPS. Del IMEI se quitan espacios y guiones antes de validarse. */
public record GpsDeviceRequest(
        @NotBlank @Imei String imei, @NotBlank @Size(max = 80) String model) {

    public GpsDeviceRequest {
        imei = imei == null ? null : Imeis.normalizar(imei);
        model = model == null ? null : model.strip();
    }
}
