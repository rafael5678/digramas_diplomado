package com.redsalud.andina.historial.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Copia local del historial (modelo de LECTURA, idea de CQRS): evita ir al legado en cada consulta y
 * permite responder aunque el legado esté caído. Tabla {@code historial.historial_lectura}.
 */
@Entity
@Table(schema = "historial", name = "historial_lectura")
public class HistorialLectura {

    @Id
    @Column(name = "paciente_id")
    private String pacienteId; // Una copia por paciente.

    @Column(nullable = false, length = 2000)
    private String resumen;

    @Column(name = "fresca_hasta", nullable = false)
    private Instant frescaHasta; // Hasta cuándo se considera vigente la copia.

    protected HistorialLectura() {
        // Requerido por JPA.
    }

    public HistorialLectura(String pacienteId, String resumen, Instant frescaHasta) {
        this.pacienteId = pacienteId;
        this.resumen = resumen;
        this.frescaHasta = frescaHasta;
    }

    public String getResumen() {
        return resumen;
    }

    /** ¿La copia sigue vigente en este momento? */
    public boolean vigente(Instant ahora) {
        return frescaHasta.isAfter(ahora);
    }
}
