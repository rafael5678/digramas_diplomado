package com.redsalud.andina.sincronizacion.dominio;

/** Por qué no se aplicó un cambio. Cada motivo tiene su estado visible para el centro. */
public enum MotivoRechazo {

    /** Recurso crítico editado sobre una versión que ya no es la vigente. */
    VERSION_DESACTUALIZADA(EstadoCambio.CONFLICTO_DE_VERSION),

    /** El agregado ya existe con otro tipo de recurso. */
    TIPO_INCOMPATIBLE(EstadoCambio.TIPO_INCOMPATIBLE);

    private final EstadoCambio estado;

    MotivoRechazo(EstadoCambio estado) {
        this.estado = estado;
    }

    public EstadoCambio estado() {
        return estado;
    }
}
