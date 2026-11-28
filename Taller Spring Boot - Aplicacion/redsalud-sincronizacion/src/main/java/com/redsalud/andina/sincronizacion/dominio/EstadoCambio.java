package com.redsalud.andina.sincronizacion.dominio;

/** Lo que le pasó a UN cambio del lote. Es lo que el centro lee para saber si debe reintentar. */
public enum EstadoCambio {

    APLICADO,
    FUSIONADO,
    SIN_CAMBIOS,
    CONFLICTO_DE_VERSION,
    TIPO_INCOMPATIBLE;

    public boolean esRechazo() {
        return this == CONFLICTO_DE_VERSION || this == TIPO_INCOMPATIBLE;
    }
}
