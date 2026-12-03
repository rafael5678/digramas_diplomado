package com.redsalud.andina.historial.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Pruebas UNITARIAS de la protección del legado (sin Spring ni base de datos).
 * Demuestran las dos promesas del ADR-002: el tiempo límite y el circuito.
 */
class ProteccionLegadoTest {

    @Test
    void siElLegadoTardaMasDelLimiteNoEspera() {
        // Legado falso que tarda 5 segundos (lambda que implementa LegadoCliente).
        LegadoCliente lento = pacienteId -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return pacienteId + "|tarde";
        };
        // Límite de 200 ms para que la prueba sea rápida.
        ProteccionLegado proteccion = new ProteccionLegado(lento, Duration.ofMillis(200), 3, Duration.ofSeconds(30));

        // A los 200 ms deja de esperar y lanza LegadoNoDisponible (no espera los 5 s).
        assertThatThrownBy(() -> proteccion.traerResumen("p-1")).isInstanceOf(LegadoNoDisponible.class);
    }

    @Test
    void trasTresFallosElCircuitoNoVuelveALlamar() {
        int[] llamadas = {0}; // Arreglo para poder modificar el contador dentro de la lambda.
        LegadoCliente caido = pacienteId -> {
            llamadas[0]++;
            throw new LegadoNoDisponible();
        };
        ProteccionLegado proteccion = new ProteccionLegado(caido, Duration.ofSeconds(2), 3, Duration.ofSeconds(30));

        // Tres fallos seguidos: el circuito se abre.
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> proteccion.traerResumen("p-1")).isInstanceOf(LegadoNoDisponible.class);
        }
        // Cuarta llamada: falla igual, pero SIN llamar al legado...
        assertThatThrownBy(() -> proteccion.traerResumen("p-1")).isInstanceOf(LegadoNoDisponible.class);
        // ...por eso el legado solo recibió 3 llamadas.
        assertThat(llamadas[0]).isEqualTo(3);
    }
}
