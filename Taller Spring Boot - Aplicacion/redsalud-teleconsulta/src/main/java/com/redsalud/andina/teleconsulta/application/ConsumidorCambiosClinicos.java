package com.redsalud.andina.teleconsulta.application;

import com.redsalud.andina.comun.CambioClinicoSincronizado;
import com.redsalud.andina.teleconsulta.persistence.EventoProcesado;
import com.redsalud.andina.teleconsulta.persistence.EventoProcesadoRepositorio;
import java.time.Instant;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * CONSUMIDOR IDEMPOTENTE de los cambios sincronizados (patrón Idempotent Consumer).
 *
 * <p>El outbox entrega "al menos una vez": el mismo evento puede llegar dos veces. Antes se descartaban los
 * repetidos con un {@code Set} en memoria, que se vaciaba al reiniciar. Ahora el id del evento se guarda en
 * la tabla {@code teleconsulta.evento_procesado}, en la MISMA transacción que el efecto: o quedan los dos o
 * ninguno, y la memoria sobrevive a reinicios y a varias instancias.</p>
 */
@Component
public class ConsumidorCambiosClinicos {

    private final EventoProcesadoRepositorio procesados;
    private final TeleconsultaService teleconsulta;

    public ConsumidorCambiosClinicos(EventoProcesadoRepositorio procesados, TeleconsultaService teleconsulta) {
        this.procesados = procesados;
        this.teleconsulta = teleconsulta;
    }

    /**
     * Aplica el evento una sola vez. Es {@code void} a propósito: en Spring, lo que devuelve un
     * {@code @EventListener} se publica como otro evento.
     */
    @EventListener
    @Transactional
    public void alSincronizar(CambioClinicoSincronizado evento) {
        if (procesados.existsById(evento.eventoId())) {
            return; // Entrega repetida: ya se aplicó, se descarta.
        }
        procesados.save(new EventoProcesado(evento.eventoId(), Instant.now()));
        if (evento.asistencial()) {
            teleconsulta.asegurarEpisodio(evento.agregadoId());
        }
    }
}
