package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

import java.util.function.Supplier;

/**
 * PUERTO DE SALIDA · La transacción como dependencia. El servicio decide QUÉ va junto (estados + llave +
 * eventos) sin depender de Spring.
 *
 * <p>Si la base de datos detecta una carrera al confirmar (llave duplicada, bloqueo optimista), la
 * implementación deshace TODO y lanza {@link ConcurrenciaDetectada}. Nunca deja una transacción a medias.</p>
 */
public interface UnidadDeTrabajo {

    <T> T enTransaccion(Supplier<T> trabajo);

    default void ejecutar(Runnable trabajo) {
        enTransaccion(() -> {
            trabajo.run();
            return Boolean.TRUE;
        });
    }
}
