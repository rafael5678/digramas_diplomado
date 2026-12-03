package com.redsalud.andina.historial.adapter;

import org.springframework.stereotype.Component;

/**
 * Simulación del servicio SOAP del legado para correr sin el sistema real.
 *
 * <p>Tiene un "interruptor" {@link #caido(boolean)} que las pruebas usan para simular que el legado se cayó
 * y comprobar que la API sigue respondiendo con la copia (degradación).</p>
 */
@Component // Es la implementación de LegadoCliente que Spring inyecta.
public class LegadoSoapSimulado implements LegadoCliente {

    private boolean caido;

    /** Prende o apaga la falla simulada. */
    public void caido(boolean caido) {
        this.caido = caido;
    }

    @Override
    public String traerResumen(String pacienteId) {
        if (caido) {
            throw new LegadoNoDisponible();
        }
        // Formato propio del legado: "id|resumen". Nuestro modelo no usa este formato: lo traduce TraduccionLegado.
        return pacienteId + "|Historia disponible en el legado";
    }
}
