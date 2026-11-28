package com.redsalud.andina.sincronizacion.dominio;

/**
 * Política para NOTA_CLINICA y SIGNOS_VITALES: last-writer-wins POR CAMPO con el sello del centro.
 *
 * <p>No se mira la versión: dos médicos pueden editar campos distintos sin estorbarse, y si editan el mismo
 * campo gana la edición más reciente. El valor perdedor no se borra: viaja en el evento de conflicto para
 * que Auditoría guarde los dos. Lo asistencial nunca se rechaza, porque un rechazo haría perder la nota.</p>
 */
public final class FusionPorCampo implements PoliticaDeConflicto {

    static final FusionPorCampo INSTANCIA = new FusionPorCampo();

    private FusionPorCampo() {
    }

    @Override
    public Decision decidir(EstadoClinico actual, CambioClinico cambio, String centroId) {
        ValorSellado entrante = new ValorSellado(cambio.valor(), cambio.selladoEn(), centroId);
        return actual.valorDe(cambio.campo())
                .map(vigente -> resolver(actual, cambio.campo(), vigente, entrante))
                .orElseGet(() -> new Decision.Aplicado(actual.conValor(cambio.campo(), entrante)));
    }

    private static Decision resolver(EstadoClinico actual, String campo, ValorSellado vigente, ValorSellado entrante) {
        if (vigente.mismoValorQue(entrante)) {
            return new Decision.SinCambios(actual);
        }
        boolean ganaElEntrante = entrante.esMasRecienteQue(vigente);
        EstadoClinico resultado = ganaElEntrante ? actual.conValor(campo, entrante) : actual;
        return new Decision.Fusionado(resultado, vigente, entrante, ganaElEntrante);
    }
}
