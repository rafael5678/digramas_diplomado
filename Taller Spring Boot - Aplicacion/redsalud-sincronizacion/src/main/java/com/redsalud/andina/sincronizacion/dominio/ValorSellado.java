package com.redsalud.andina.sincronizacion.dominio;

import static java.util.Objects.requireNonNull;

import java.time.Instant;
import java.util.Comparator;

/**
 * VALUE OBJECT · El valor vigente de un campo, con cuándo y en qué centro se escribió.
 *
 * <p>Guardar el sello junto al valor es lo que permite "last-writer-wins por campo": se compara la hora de
 * la EDICIÓN (reloj del centro), no la hora de llegada al servidor.</p>
 */
public record ValorSellado(String valor, Instant selladoEn, String centroId) {

    /** Más reciente primero por sello; en empate decide el centro, para que el resultado sea determinista. */
    private static final Comparator<ValorSellado> ANTIGUEDAD =
            Comparator.comparing(ValorSellado::selladoEn).thenComparing(ValorSellado::centroId);

    public ValorSellado {
        requireNonNull(valor, "valor");
        requireNonNull(selladoEn, "selladoEn");
        Textos.exigir(centroId, "centroId");
    }

    public boolean esMasRecienteQue(ValorSellado otro) {
        return ANTIGUEDAD.compare(this, otro) > 0;
    }

    public boolean mismoValorQue(ValorSellado otro) {
        return valor.equals(otro.valor());
    }
}
