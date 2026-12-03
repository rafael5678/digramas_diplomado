package com.redsalud.andina.sincronizacion.dominio;

/**
 * Resultado de un cambio, tal como se devuelve al centro y se guarda junto a la llave.
 *
 * @param versionResultante versión del recurso después de decidir (la vigente si se rechazó)
 */
public record ResultadoCambio(String agregadoId, String campo, EstadoCambio estado,
                              long versionBase, long versionResultante) {

    /** Traduce la decisión del dominio a lo que ve el centro. El switch es exhaustivo (Decision es sealed). */
    public static ResultadoCambio de(CambioClinico cambio, Decision decision) {
        EstadoCambio estado = switch (decision) {
            case Decision.Aplicado aplicado -> EstadoCambio.APLICADO;
            case Decision.Fusionado fusionado -> EstadoCambio.FUSIONADO;
            case Decision.SinCambios sinCambios -> EstadoCambio.SIN_CAMBIOS;
            case Decision.Rechazado rechazado -> rechazado.motivo().estado();
        };
        return new ResultadoCambio(cambio.agregadoId(), cambio.campo(), estado, cambio.versionBase(),
                decision.versionResultante());
    }

    public boolean fueRechazado() {
        return estado.esRechazo();
    }
}
