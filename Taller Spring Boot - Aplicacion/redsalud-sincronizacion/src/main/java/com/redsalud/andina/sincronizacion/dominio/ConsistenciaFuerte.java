package com.redsalud.andina.sincronizacion.dominio;

/**
 * Política para CUPO y RECETA_FIRMADA: el cambio solo entra si el centro editó sobre la versión vigente.
 *
 * <p>Si otra sede cambió el recurso mientras el centro estaba sin conexión, aplicar el cambio pisaría un dato
 * más nuevo (un cupo reservado dos veces). Se rechaza y el centro debe reintentar contra el servidor.</p>
 */
public final class ConsistenciaFuerte implements PoliticaDeConflicto {

    static final ConsistenciaFuerte INSTANCIA = new ConsistenciaFuerte();

    private ConsistenciaFuerte() {
    }

    @Override
    public Decision decidir(EstadoClinico actual, CambioClinico cambio, String centroId) {
        if (cambio.versionBase() != actual.version()) {
            return new Decision.Rechazado(MotivoRechazo.VERSION_DESACTUALIZADA, actual.version());
        }
        ValorSellado entrante = new ValorSellado(cambio.valor(), cambio.selladoEn(), centroId);
        return actual.valorDe(cambio.campo())
                .filter(entrante::mismoValorQue)
                .<Decision>map(igual -> new Decision.SinCambios(actual))
                .orElseGet(() -> new Decision.Aplicado(actual.conValor(cambio.campo(), entrante)));
    }
}
