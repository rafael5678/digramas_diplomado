package com.redsalud.andina.receta.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Fila de la tabla {@code receta.outbox}: un mensaje que todavía no ha salido hacia farmacia.
 *
 * <p>Vive en el esquema del módulo Receta: el outbox es parte del módulo que produce el evento.</p>
 */
@Entity
@Table(schema = "receta", name = "outbox")
public class MensajeOutbox {

    @Id
    private String id; // Id del mensaje: sirve para deduplicar si sale dos veces.

    @Column(nullable = false)
    private String tipo; // Qué evento es ("RecetaFirmada").

    @Column(nullable = false, length = 2000)
    private String cuerpo; // Lo que se envía a la cola.

    @Column(nullable = false)
    private String estado; // PENDIENTE al crearse (hoy la fila se borra al despachar).

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected MensajeOutbox() {
        // Requerido por JPA.
    }

    public MensajeOutbox(String id, String tipo, String cuerpo, Instant creadoEn) {
        this.id = id;
        this.tipo = tipo;
        this.cuerpo = cuerpo;
        this.estado = "PENDIENTE";
        this.creadoEn = creadoEn;
    }

    public String getCuerpo() {
        return cuerpo;
    }
}
