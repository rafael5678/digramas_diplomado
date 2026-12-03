package com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada;

import com.redsalud.andina.sincronizacion.dominio.ResultadoCambio;
import java.util.List;

/**
 * Respuesta del caso de uso. {@code sealed}: el controlador hace un {@code switch} exhaustivo y el compilador
 * obliga a traducir cada caso a su código HTTP. Responde la pregunta "¿cómo sabe el centro si falló?".
 */
public sealed interface ResultadoSincronizacion {

    /** El lote se aplicó ahora. Trae el resultado de cada cambio. */
    record Procesado(String llave, List<ResultadoCambio> resultados) implements ResultadoSincronizacion {
        public Procesado {
            resultados = List.copyOf(resultados);
        }

        /** Si ningún cambio entró, el lote completo fue un conflicto (HTTP 409). */
        public boolean todosRechazados() {
            return resultados.stream().allMatch(ResultadoCambio::fueRechazado);
        }
    }

    /** El mismo lote ya se había procesado: se devuelve la respuesta original, sin efectos. */
    record Repetido(Procesado original) implements ResultadoSincronizacion {
    }

    /** La llave ya se usó con OTRO contenido: no se devuelve la respuesta de un lote ajeno. */
    record LlaveReutilizada(String llave) implements ResultadoSincronizacion {
    }

    /** El lote no cumple el contrato. No se guardó nada: se puede corregir y reenviar con la misma llave. */
    record Invalido(List<String> motivos) implements ResultadoSincronizacion {
        public Invalido {
            motivos = List.copyOf(motivos);
        }
    }

    /** Otra petición está aplicando esta llave o este recurso en este instante. */
    record ReintentarMasTarde(String llave) implements ResultadoSincronizacion {
    }
}
