package com.redsalud.andina.sincronizacion.infraestructura.configuracion;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.ConcurrenciaDetectada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.UnidadDeTrabajo;
import java.util.function.Supplier;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * ADAPTADOR · Implementa la unidad de trabajo con la transacción de Spring.
 *
 * <p>Arregla el problema de la versión anterior: allí se atrapaba la llave duplicada DENTRO de la
 * transacción, que quedaba marcada "rollback-only" y terminaba en error 500 al confirmar. Aquí la excepción
 * sale de la transacción, Spring la deshace completa y recién entonces se traduce a
 * {@link ConcurrenciaDetectada}, que el servicio convierte en una respuesta válida.</p>
 */
public class UnidadDeTrabajoTransaccional implements UnidadDeTrabajo {

    private final TransactionTemplate transaccion;

    public UnidadDeTrabajoTransaccional(TransactionTemplate transaccion) {
        this.transaccion = transaccion;
    }

    @Override
    public <T> T enTransaccion(Supplier<T> trabajo) {
        try {
            return transaccion.execute(estado -> trabajo.get());
        } catch (DataIntegrityViolationException | ConcurrencyFailureException carrera) {
            throw new ConcurrenciaDetectada(carrera);
        }
    }
}
