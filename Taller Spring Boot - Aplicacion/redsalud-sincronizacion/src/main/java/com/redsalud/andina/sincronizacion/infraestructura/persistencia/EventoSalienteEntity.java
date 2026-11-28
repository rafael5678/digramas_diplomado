package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA de {@code sincronizacion.evento_saliente} (el outbox). Guarda el evento como JSON con su tipo,
 * y el rastro de la publicación: estado, intentos y último error. A diferencia del outbox anterior, la fila
 * NO se borra al publicar: queda como evidencia de qué salió y cuándo.
 */
@Entity
@Table(schema = "sincronizacion", name = "evento_saliente")
public class EventoSalienteEntity {

    private static final int LARGO_ERROR = 500;

    @Id
    private String id; // = eventoId: el consumidor lo usa para descartar repetidos.

    @Column(name = "agregado_id", nullable = false)
    private String agregadoId;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false, length = 4000)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPublicacion estado;

    @Column(nullable = false)
    private int intentos;

    @Column(name = "ultimo_error", length = LARGO_ERROR)
    private String ultimoError;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(nullable = false)
    private int orden; // Posición dentro del lote: desempata eventos guardados en el mismo instante.

    @Column(name = "publicado_en")
    private Instant publicadoEn;

    protected EventoSalienteEntity() {
        // Requerido por JPA.
    }

    static EventoSalienteEntity pendiente(String id, String agregadoId, String tipo, String payload,
                                          Instant creadoEn, int orden) {
        EventoSalienteEntity fila = new EventoSalienteEntity();
        fila.id = id;
        fila.agregadoId = agregadoId;
        fila.tipo = tipo;
        fila.payload = payload;
        fila.estado = EstadoPublicacion.PENDIENTE;
        fila.creadoEn = creadoEn;
        fila.orden = orden;
        return fila;
    }

    void marcarPublicado(Instant cuando) {
        estado = EstadoPublicacion.PUBLICADO;
        publicadoEn = cuando;
        intentos++;
    }

    void registrarFallo(String error) {
        intentos++;
        ultimoError = error.length() > LARGO_ERROR ? error.substring(0, LARGO_ERROR) : error;
    }

    String tipo() {
        return tipo;
    }

    String payload() {
        return payload;
    }

    int intentos() {
        return intentos;
    }
}
