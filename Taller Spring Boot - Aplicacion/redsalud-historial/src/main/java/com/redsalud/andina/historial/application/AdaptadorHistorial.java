package com.redsalud.andina.historial.application;

import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.historial.adapter.ProteccionLegado;
import com.redsalud.andina.historial.adapter.TraduccionLegado;
import com.redsalud.andina.historial.api.HistorialClinicoPort;
import com.redsalud.andina.historial.api.HistorialConsulta;
import com.redsalud.andina.historial.persistence.HistorialLectura;
import com.redsalud.andina.historial.persistence.HistorialRepositorio;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Módulo HISTORIAL (RF-06): la frontera con el sistema legado. Implementa el puerto {@link HistorialClinicoPort}.
 *
 * <p>Flujo de una consulta:</p>
 * <ol>
 *   <li>Si hay una COPIA vigente en nuestra base (modelo de lectura, CQRS) → se responde con ella: FRESCO.</li>
 *   <li>Si no, se llama al legado PROTEGIDO (timeout + circuit breaker), se TRADUCE (ACL) y se guarda la copia: LEGADO.</li>
 *   <li>Si el legado falla → DEGRADACIÓN: se devuelve la última copia aunque esté vencida: VENCIDO.
 *       La API nunca responde 500 por culpa del sistema viejo.</li>
 * </ol>
 */
@Service
public class AdaptadorHistorial implements HistorialClinicoPort {

    private final HistorialRepositorio copias;        // Tabla historial.historial_lectura (la copia local).
    private final ProteccionLegado legado;            // Llamada protegida al legado.
    private final ApplicationEventPublisher eventos;  // Para auditar cada lectura.

    public AdaptadorHistorial(HistorialRepositorio copias, ProteccionLegado legado, ApplicationEventPublisher eventos) {
        this.copias = copias;
        this.legado = legado;
        this.eventos = eventos;
    }

    @Override
    @Transactional
    public HistorialConsulta consultar(String pacienteId) {
        HistorialLectura copia = copias.findById(pacienteId).orElse(null);
        HistorialConsulta consulta;
        if (copia != null && copia.vigente(Instant.now())) {
            consulta = new HistorialConsulta(copia.getResumen(), "FRESCO"); // Paso 1: la copia sirve.
        } else {
            consulta = consultarLegado(pacienteId, copia);                   // Pasos 2 y 3.
        }
        return consulta;
    }

    /**
     * Lo que usa la API: consulta y además AUDITA la lectura (RF-08: toda lectura de historia clínica
     * queda registrada, lo exige la regulación del caso).
     */
    public HistorialConsulta consultar(String pacienteId, Actor actor) {
        HistorialConsulta consulta = consultar(pacienteId);
        eventos.publishEvent(new AccesoClinico(actor.id(), "historial:" + pacienteId, "lectura", true));
        return consulta;
    }

    private HistorialConsulta consultarLegado(String pacienteId, HistorialLectura copia) {
        try {
            // Paso 2: legado protegido → traducción al modelo nuestro → se guarda la nueva copia.
            HistorialLectura traducida = TraduccionLegado.aCanonico(pacienteId, legado.traerResumen(pacienteId));
            copias.save(traducida);
            return new HistorialConsulta(traducida.getResumen(), "LEGADO");
        } catch (RuntimeException ex) {
            // Paso 3: degradación. Se prefiere un dato viejo marcado como VENCIDO a un error.
            if (copia != null) {
                return new HistorialConsulta(copia.getResumen(), "VENCIDO");
            }
            return new HistorialConsulta("sin copia disponible", "VENCIDO");
        }
    }
}
