package com.redsalud.andina.teleconsulta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Entidad JPA: tabla {@code teleconsulta.episodio}.
 *
 * <p>Su PRIMARY KEY es el id que genera el centro: es la "restricción única" del diagrama de la Sesión 3.
 * Dos inserts del mismo episodio nunca producen dos filas.</p>
 */
@Entity
@Table(schema = "teleconsulta", name = "episodio")
public class Episodio {

    @Id
    private String id; // Generado en el centro (estable entre reintentos).

    @Column(name = "cupo_id", nullable = false)
    private String cupoId;

    @Column(nullable = false)
    private boolean cerrado;

    @Version
    private long version; // Bloqueo optimista.

    protected Episodio() {
        // Requerido por JPA.
    }

    public Episodio(String id, String cupoId) {
        this.id = id;
        this.cupoId = cupoId;
    }

    public void cerrar() {
        this.cerrado = true;
    }

    public boolean isCerrado() {
        return cerrado;
    }

    public String getCupoId() {
        return cupoId;
    }

    public String getId() {
        return id;
    }
}
