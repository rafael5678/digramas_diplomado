package com.redsalud.andina.historial.adapter;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Protege la plataforma de un legado lento o caído con dos patrones de resiliencia (ADR-002):
 *
 * <ol>
 *   <li><b>Tiempo límite (timeout):</b> se espera al legado como máximo 2 segundos, el mismo límite que tiene
 *       el especialista para ver el historial. Si tarda más, se corta.</li>
 *   <li><b>Circuit breaker (cortocircuito):</b> tras 3 fallos seguidos el circuito se ABRE por 30 segundos y
 *       durante ese tiempo ni siquiera se llama al legado. Así no se gastan hilos esperando a un sistema que
 *       ya sabemos que está caído, y el legado tiene tiempo de recuperarse.</li>
 * </ol>
 *
 * <p>Está hecho a mano para que se vea el mecanismo; en producción se usaría una librería como Resilience4j.</p>
 */
@Component
public class ProteccionLegado {

    private final LegadoCliente legado;       // El legado real (o simulado).
    private final Duration limite;            // Tiempo máximo de espera por llamada.
    private final int umbral;                 // Fallos seguidos que abren el circuito.
    private final Duration pausa;             // Cuánto tiempo queda abierto el circuito.
    private int fallos;                       // Fallos seguidos hasta ahora.
    private Instant abiertoHasta = Instant.EPOCH; // EPOCH (1970) = circuito cerrado.

    /** Constructor que usa Spring: valores del ADR-002 (2 s, 3 fallos, 30 s). */
    @Autowired
    public ProteccionLegado(LegadoCliente legado) {
        this(legado, Duration.ofSeconds(2), 3, Duration.ofSeconds(30));
    }

    /** Constructor para las pruebas: permite usar tiempos cortos (visibilidad de paquete). */
    ProteccionLegado(LegadoCliente legado, Duration limite, int umbral, Duration pausa) {
        this.legado = legado;
        this.limite = limite;
        this.umbral = umbral;
        this.pausa = pausa;
    }

    public String traerResumen(String pacienteId) {
        if (circuitoAbierto()) {
            throw new LegadoNoDisponible(); // Circuito abierto: falla rápido, sin llamar al legado.
        }
        // Se llama al legado en otro hilo (virtual, Java 21) para poder dejar de esperarlo a los 2 segundos.
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> futuro = hilos.submit(() -> legado.traerResumen(pacienteId));
            try {
                String texto = futuro.get(limite.toMillis(), TimeUnit.MILLISECONDS); // Espera máximo "limite".
                exito();
                return texto;
            } catch (TimeoutException ex) {
                futuro.cancel(true); // Tardó demasiado: se interrumpe la llamada y cuenta como fallo.
                fallo();
                throw new LegadoNoDisponible();
            } catch (ExecutionException ex) {
                fallo(); // El legado lanzó un error: cuenta como fallo.
                if (ex.getCause() instanceof RuntimeException causa) {
                    throw causa; // Se relanza el error original (por ejemplo LegadoNoDisponible).
                }
                throw new LegadoNoDisponible();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt(); // Buena práctica: conservar la marca de interrupción.
                fallo();
                throw new LegadoNoDisponible();
            }
        }
    }

    // synchronized: varias peticiones pueden usar el circuito a la vez; así el contador no se corrompe.

    /** El circuito está abierto mientras no haya pasado la hora "abiertoHasta". */
    private synchronized boolean circuitoAbierto() {
        return Instant.now().isBefore(abiertoHasta);
    }

    /** Una llamada buena reinicia el conteo y cierra el circuito. */
    private synchronized void exito() {
        fallos = 0;
        abiertoHasta = Instant.EPOCH;
    }

    /** Suma un fallo; al llegar al umbral abre el circuito durante "pausa". */
    private synchronized void fallo() {
        fallos++;
        if (fallos >= umbral) {
            abiertoHasta = Instant.now().plus(pausa);
            fallos = 0;
        }
    }
}
