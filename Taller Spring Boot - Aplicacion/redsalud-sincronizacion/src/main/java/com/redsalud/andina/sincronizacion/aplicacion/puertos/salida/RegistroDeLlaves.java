package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

import com.redsalud.andina.sincronizacion.dominio.Huella;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import com.redsalud.andina.sincronizacion.dominio.ResultadoCambio;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * PUERTO DE SALIDA · Llaves de idempotencia ya procesadas. Debe ser PERSISTENTE (no memoria) para que la
 * respuesta sobreviva a reinicios y sea la misma en todas las instancias.
 */
public interface RegistroDeLlaves {

    Optional<LlaveProcesada> buscar(LlaveIdempotencia llave);

    /** Inserta la llave. Si ya existe, la implementación debe fallar (PRIMARY KEY), nunca sobrescribir. */
    void registrar(LlaveProcesada llave);

    /** La llave, la huella del contenido y la respuesta exacta que se dio. */
    record LlaveProcesada(LlaveIdempotencia llave, Huella huella, List<ResultadoCambio> resultados, Instant procesadaEn) {
        public LlaveProcesada {
            resultados = List.copyOf(resultados);
        }
    }
}
