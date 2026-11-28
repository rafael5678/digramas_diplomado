package com.redsalud.andina.auditoria.application;

import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.ValoresEnConflicto;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Módulo AUDITORÍA (RF-08): registra quién vio o cambió un dato clínico y los conflictos de sincronización.
 *
 * <p>No lo llama nadie directamente: escucha eventos. Por eso es el primer candidato a salir del
 * monolito (ADR-001): si mañana es un servicio aparte, los demás módulos siguen publicando igual.</p>
 *
 * <p>Las listas son seguras entre hilos: los eventos de sincronización llegan desde la tarea programada que
 * publica el outbox, al mismo tiempo que las peticiones HTTP.</p>
 *
 * <p>Ojo, esqueleto: guarda en listas en memoria. Se pierde al reiniciar. En el despliegue real iría a un
 * almacén inmutable de auditoría fuera de Aurora.</p>
 */
@Service
public class AuditoriaService {

    private final List<AccesoClinico> registros = new CopyOnWriteArrayList<>();       // Bitácora de accesos.
    private final List<ValoresEnConflicto> conflictos = new CopyOnWriteArrayList<>(); // Conflictos con AMBOS valores.

    /**
     * {@code @EventListener}: se ejecuta en cuanto alguien publica un {@link AccesoClinico}, en el mismo
     * hilo y la misma transacción de quien lo publicó (a diferencia de @TransactionalEventListener).
     */
    @EventListener
    public void registrar(AccesoClinico evento) {
        registros.add(evento);
    }

    /** Guarda el conflicto completo: el valor que había y el que llegó. Nada se descarta. */
    @EventListener
    public void registrar(ValoresEnConflicto evento) {
        conflictos.add(evento);
    }

    public int cantidad() {
        return registros.size();
    }

    /** Copia inmutable de la bitácora de accesos (incluye los cambios rechazados con permitido=false). */
    public List<AccesoClinico> accesos() {
        return List.copyOf(registros);
    }

    /** Copia inmutable: quien consulta no puede modificar la bitácora. */
    public List<ValoresEnConflicto> conflictos() {
        return List.copyOf(conflictos);
    }
}
