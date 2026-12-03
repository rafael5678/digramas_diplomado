package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.dominio.EstadoCambio;
import com.redsalud.andina.sincronizacion.dominio.ResultadoCambio;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Una fila de {@code sincronizacion.llave_resultado}: el resultado de un cambio, para repetir la respuesta. */
@Embeddable
public class ResultadoEmbebido {

    @Column(name = "agregado_id", nullable = false)
    private String agregadoId;

    @Column(nullable = false)
    private String campo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCambio estado;

    @Column(name = "version_base", nullable = false)
    private long versionBase;

    @Column(name = "version_resultante", nullable = false)
    private long versionResultante;

    protected ResultadoEmbebido() {
        // Requerido por JPA.
    }

    static ResultadoEmbebido desde(ResultadoCambio resultado) {
        ResultadoEmbebido fila = new ResultadoEmbebido();
        fila.agregadoId = resultado.agregadoId();
        fila.campo = resultado.campo();
        fila.estado = resultado.estado();
        fila.versionBase = resultado.versionBase();
        fila.versionResultante = resultado.versionResultante();
        return fila;
    }

    ResultadoCambio aDominio() {
        return new ResultadoCambio(agregadoId, campo, estado, versionBase, versionResultante);
    }
}
