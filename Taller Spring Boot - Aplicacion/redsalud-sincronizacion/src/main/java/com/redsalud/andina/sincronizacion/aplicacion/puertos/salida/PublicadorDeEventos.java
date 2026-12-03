package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

import com.redsalud.andina.sincronizacion.dominio.EventoClinico;

/**
 * PUERTO DE SALIDA · Entrega un evento a quien lo consume. Hoy es un evento de Spring dentro del proceso;
 * en AWS sería SQS FIFO. Cambiar de uno a otro es escribir otro adaptador, sin tocar el dominio.
 */
@FunctionalInterface
public interface PublicadorDeEventos {

    /** Lanza una excepción si no pudo entregar: el evento queda pendiente para la próxima pasada. */
    void publicar(EventoClinico evento);
}
