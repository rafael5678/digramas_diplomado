package com.redsalud.andina.receta.application;

import com.redsalud.andina.receta.persistence.MensajeOutbox;
import com.redsalud.andina.receta.persistence.OutboxRepositorio;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El PUBLICADOR del patrón Outbox para recetas.
 *
 * <p>Corre solo, cada cierto tiempo, y mueve los mensajes pendientes de la tabla {@code receta.outbox}
 * a la cola de farmacia. Así la firma de la receta (en {@link RecetaService}) nunca depende de que la cola
 * esté disponible en ese instante.</p>
 */
@Service
public class DespachoOutbox {

    private final OutboxRepositorio salida;  // Tabla receta.outbox.
    private final ColaFarmacia farmacia;     // Destino: la cola de la farmacia.

    public DespachoOutbox(OutboxRepositorio salida, ColaFarmacia farmacia) {
        this.salida = salida;
        this.farmacia = farmacia;
    }

    /**
     * {@code @Scheduled(fixedDelay)}: se repite cada "redsalud.outbox.pausa" milisegundos contados desde
     * que terminó la ejecución anterior (5 s en application.yml; 1 hora en las pruebas para que no compita
     * con ellas). Requiere {@code @EnableScheduling} en RedSaludApplication.
     */
    @Scheduled(fixedDelayString = "${redsalud.outbox.pausa:5000}")
    @Transactional
    public int despachar() {
        List<MensajeOutbox> pendientes = salida.findAll(); // Todo lo que quedó escrito al firmar recetas.
        for (MensajeOutbox mensaje : pendientes) {
            farmacia.enviar(mensaje.getCuerpo()); // Entrega a la cola.
        }
        // El outbox solo TRANSPORTA: una vez entregado, la fila se borra (no es un historial).
        // Si el proceso cae después de enviar y antes de borrar, el mensaje saldrá otra vez en la próxima
        // pasada: entrega "al menos una vez" (at-least-once). Por eso el consumidor debe ser idempotente.
        salida.deleteAll(pendientes);
        return pendientes.size(); // Cuántos salieron (las pruebas lo verifican).
    }
}
