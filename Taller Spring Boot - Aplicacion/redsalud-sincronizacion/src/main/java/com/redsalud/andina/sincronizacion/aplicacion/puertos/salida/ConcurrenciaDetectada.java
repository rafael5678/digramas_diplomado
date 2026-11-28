package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

/**
 * Otra transacción confirmó primero sobre la misma llave o el mismo recurso. Es el único caso que viaja como
 * excepción, porque lo detecta la base de datos al confirmar y no la lógica del servicio.
 */
public class ConcurrenciaDetectada extends RuntimeException {

    public ConcurrenciaDetectada(Throwable causa) {
        super("otra transacción confirmó primero", causa);
    }
}
