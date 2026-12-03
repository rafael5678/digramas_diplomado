package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import java.time.Instant;
import java.util.List;

/**
 * PUERTO DE SALIDA · Transactional outbox. Los eventos se guardan en la MISMA transacción que el cambio
 * que los produjo; así no puede quedar un cambio sin su evento ni un evento sin su cambio.
 */
public interface BandejaDeSalida {

    void guardar(List<EventoClinico> eventos);

    /** Pendientes en el orden en que se guardaron. */
    List<EventoPendiente> pendientes(int maximo);

    void marcarPublicado(String eventoId, Instant publicadoEn);

    void registrarFallo(String eventoId, String error);

    record EventoPendiente(EventoClinico evento, int intentos) {
    }
}
