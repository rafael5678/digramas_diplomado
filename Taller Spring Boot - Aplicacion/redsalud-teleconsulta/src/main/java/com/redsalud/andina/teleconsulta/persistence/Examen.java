package com.redsalud.andina.teleconsulta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Entidad JPA: tabla {@code teleconsulta.examen}. Un examen adjuntado a un episodio (RF-04). */
@Entity
@Table(schema = "teleconsulta", name = "examen")
public class Examen {

    @Id
    private String id;

    @Column(name = "episodio_id", nullable = false)
    private String episodioId;

    @Column(nullable = false, length = 200)
    private String nombre;

    @Column(name = "adjuntado_por", nullable = false)
    private String adjuntadoPor;

    @Column(name = "adjuntado_en", nullable = false)
    private Instant adjuntadoEn;

    protected Examen() {
        // Requerido por JPA.
    }

    public Examen(String id, String episodioId, String nombre, String adjuntadoPor, Instant adjuntadoEn) {
        this.id = id;
        this.episodioId = episodioId;
        this.nombre = nombre;
        this.adjuntadoPor = adjuntadoPor;
        this.adjuntadoEn = adjuntadoEn;
    }
}
