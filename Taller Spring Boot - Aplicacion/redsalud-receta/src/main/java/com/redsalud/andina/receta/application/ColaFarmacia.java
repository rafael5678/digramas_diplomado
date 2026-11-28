package com.redsalud.andina.receta.application;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

/**
 * Simula la cola de mensajes hacia el sistema de farmacia del centro (en AWS sería SQS).
 *
 * <p>Es un {@code @Component} con una lista en memoria para poder probar el outbox sin infraestructura.
 * {@link CopyOnWriteArrayList} es segura si el despacho programado y una prueba la usan a la vez.</p>
 */
@Component
public class ColaFarmacia {

    private final List<String> mensajes = new CopyOnWriteArrayList<>();

    /** "Publica" el mensaje en la cola. */
    public void enviar(String cuerpo) {
        mensajes.add(cuerpo);
    }

    /** Lo que la farmacia ya recibió (copia inmutable, para las pruebas). */
    public List<String> mensajes() {
        return List.copyOf(mensajes);
    }
}
