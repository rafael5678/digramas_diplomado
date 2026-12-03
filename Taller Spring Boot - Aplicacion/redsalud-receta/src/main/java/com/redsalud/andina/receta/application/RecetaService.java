package com.redsalud.andina.receta.application;

import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.receta.persistence.MensajeOutbox;
import com.redsalud.andina.receta.persistence.OutboxRepositorio;
import com.redsalud.andina.receta.persistence.Receta;
import com.redsalud.andina.receta.persistence.RecetaRepositorio;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Módulo RECETA (RF-05): el especialista firma una receta y debe llegar a la farmacia del centro.
 *
 * <p>Patrón TRANSACTIONAL OUTBOX: no se envía a la farmacia aquí. Se guarda la receta Y el mensaje de
 * salida en la MISMA transacción. Si se enviara directo, podría pasar que la receta quede guardada y el
 * mensaje se pierda (o al revés) si la red falla en medio. Con el outbox, o se guardan las dos cosas o ninguna;
 * después {@link DespachoOutbox} entrega el mensaje.</p>
 */
@Service
public class RecetaService {

    private final RecetaRepositorio recetas;          // Tabla receta.receta
    private final OutboxRepositorio salida;           // Tabla receta.outbox
    private final ApplicationEventPublisher eventos;  // Para auditar la firma

    public RecetaService(RecetaRepositorio recetas, OutboxRepositorio salida, ApplicationEventPublisher eventos) {
        this.recetas = recetas;
        this.salida = salida;
        this.eventos = eventos;
    }

    /** Firma la receta. Todo lo de este método ocurre en una sola transacción ({@code @Transactional}). */
    @Transactional
    public String firmar(String episodioId, Actor actor) {
        String id = UUID.randomUUID().toString(); // Id único de la receta generado en el servidor.
        recetas.save(new Receta(id, episodioId)); // 1) La receta firmada.
        // 2) El mensaje para farmacia, en la misma transacción. Cuerpo simple: "recetaId|episodioId".
        salida.save(new MensajeOutbox(UUID.randomUUID().toString(), "RecetaFirmada", id + "|" + episodioId, Instant.now()));
        // 3) Auditoría (RF-08): quién firmó qué receta.
        eventos.publishEvent(new AccesoClinico(actor.id(), "receta:" + id, "firma", true));
        return id;
    }
}
