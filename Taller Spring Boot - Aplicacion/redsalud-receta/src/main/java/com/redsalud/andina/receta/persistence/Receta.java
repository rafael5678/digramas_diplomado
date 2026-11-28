package com.redsalud.andina.receta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Entidad JPA: tabla {@code receta.receta}. Una receta firmada asociada a un episodio de teleconsulta. */
@Entity
@Table(schema = "receta", name = "receta")
public class Receta {

    @Id
    private String id;

    @Column(name = "episodio_id", nullable = false)
    private String episodioId; // Referencia por id al episodio (dato de otro módulo, sin relación JPA).

    @Column(nullable = false)
    private boolean firmada;

    @Version
    private long version; // Bloqueo optimista.

    protected Receta() {
        // Requerido por JPA.
    }

    public Receta(String id, String episodioId) {
        this.id = id;
        this.episodioId = episodioId;
        this.firmada = true; // Solo se crea cuando el especialista firma.
    }

    public String getId() {
        return id;
    }
}
