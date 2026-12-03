package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.dominio.ValorSellado;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** Una fila de {@code sincronizacion.estado_campo}: el valor vigente de un campo con su sello. */
@Embeddable
public class CampoEmbebido {

    @Column(nullable = false, length = 2000)
    private String valor;

    @Column(name = "sellado_en", nullable = false)
    private Instant selladoEn;

    @Column(name = "centro_id", nullable = false)
    private String centroId;

    protected CampoEmbebido() {
        // Requerido por JPA.
    }

    static CampoEmbebido desde(ValorSellado valor) {
        CampoEmbebido fila = new CampoEmbebido();
        fila.valor = valor.valor();
        fila.selladoEn = valor.selladoEn();
        fila.centroId = valor.centroId();
        return fila;
    }

    ValorSellado aDominio() {
        return new ValorSellado(valor, selladoEn, centroId);
    }
}
