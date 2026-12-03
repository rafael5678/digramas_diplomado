package com.redsalud.andina.interconsulta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Entidad JPA: tabla {@code interconsulta.interconsulta}, esquema propio del módulo. */
@Entity
@Table(schema = "interconsulta", name = "interconsulta")
public class Interconsulta {

    @Id
    private String id;

    @Column(nullable = false)
    private String estado; // SOLICITADA, AGENDADA, ATENDIDA o CERRADA (RF-07).

    @Column(name = "cupo_id")
    private String cupoId; // Referencia al cupo por id, NO una relación JPA: el cupo es de otro módulo.

    @Version
    private long version; // Bloqueo optimista: dos eventos que cambian la misma fila no se pisan.

    protected Interconsulta() {
        // Requerido por JPA.
    }

    public Interconsulta(String id, String estado) {
        this.id = id;
        this.estado = estado;
    }

    /** Cambia el estado y recuerda a qué cupo quedó asociada. */
    public void marcar(String estado, String cupoId) {
        this.estado = estado;
        this.cupoId = cupoId;
    }

    public String getEstado() {
        return estado;
    }

    public String getId() {
        return id;
    }
}
