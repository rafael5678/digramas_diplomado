package com.redsalud.andina.agenda.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Entidad JPA: una fila de la tabla {@code agenda.cupo}.
 *
 * <p>{@code schema = "agenda"}: cada módulo tiene su propio esquema en la base de datos. Así se ve
 * claramente qué datos son de quién, y el día que un módulo se separe del monolito se lleva su esquema.</p>
 */
@Entity
@Table(schema = "agenda", name = "cupo")
public class Cupo {

    @Id // Llave primaria: el id del cupo.
    private String id;

    @Column(nullable = false)
    private String especialista;

    @Column(nullable = false)
    private boolean reservado; // false = libre, true = tomado.

    @Column(name = "paciente_id")
    private String pacienteId; // Para quién se reservó: alimenta las reglas de acceso del paciente y del especialista.

    @Column(name = "centro_id")
    private String centroId;   // Desde qué centro se reservó: alimenta la regla del médico rural.

    /**
     * Bloqueo optimista: JPA suma 1 en cada actualización y en el UPDATE exige que la versión no
     * haya cambiado. Si dos reservas del mismo cupo llegan a la vez, la segunda falla en vez de
     * pisar a la primera. Es lo que protege la consistencia fuerte del cupo.
     */
    @Version
    private long version;

    protected Cupo() {
        // Constructor vacío que JPA necesita para crear el objeto al leer de la base.
    }

    public Cupo(String id, String especialista) {
        this.id = id;
        this.especialista = especialista;
    }

    /** Marca el cupo como tomado para un paciente y un centro (la regla "ya reservado" la valida AgendaService). */
    public void reservar(String pacienteId, String centroId) {
        this.reservado = true;
        this.pacienteId = pacienteId;
        this.centroId = centroId;
    }

    public String getEspecialista() {
        return especialista;
    }

    public String getPacienteId() {
        return pacienteId;
    }

    public String getCentroId() {
        return centroId;
    }

    public boolean isReservado() {
        return reservado;
    }

    public String getId() {
        return id;
    }
}
