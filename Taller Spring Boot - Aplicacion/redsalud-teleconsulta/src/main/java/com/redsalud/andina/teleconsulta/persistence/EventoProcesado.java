package com.redsalud.andina.teleconsulta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA: tabla {@code teleconsulta.evento_procesado}. Una fila por evento ya aplicado; su PRIMARY KEY
 * impide aplicar dos veces el mismo evento aunque llegue repetido.
 */
@Entity
@Table(schema = "teleconsulta", name = "evento_procesado")
public class EventoProcesado {

    @Id
    @Column(name = "evento_id")
    private String eventoId;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    protected EventoProcesado() {
        // Requerido por JPA.
    }

    public EventoProcesado(String eventoId, Instant procesadoEn) {
        this.eventoId = eventoId;
        this.procesadoEn = procesadoEn;
    }
}
