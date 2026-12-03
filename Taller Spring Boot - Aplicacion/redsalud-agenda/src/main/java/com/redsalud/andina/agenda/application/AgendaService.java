package com.redsalud.andina.agenda.application;

import com.redsalud.andina.agenda.persistence.Cupo;
import com.redsalud.andina.agenda.persistence.CupoRepositorio;
import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.comun.CupoReservado;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Módulo AGENDA (RF-02): reservar un cupo de los 9 especialistas.
 *
 * <p>Es un dato de CONSISTENCIA FUERTE: un cupo no se puede dar dos veces. Por eso solo se reserva
 * en línea contra el servidor; desde la cola offline solo entra si trae la versión vigente (Sincronización).</p>
 *
 * <p>Agenda solo escribe en su propia tabla ({@code agenda.cupo}). Para que otros módulos se enteren
 * publica eventos; no llama a Interconsulta ni a Reportes (ADR-001: entre módulos circulan eventos, no tablas).</p>
 */
@Service
public class AgendaService {

    private final CupoRepositorio cupos;              // Acceso a la tabla agenda.cupo (Spring Data JPA).
    private final ApplicationEventPublisher eventos;  // Bus de eventos de Spring, dentro del mismo proceso.

    // Inyección por constructor: Spring entrega las dependencias; la clase no las crea con "new".
    public AgendaService(CupoRepositorio cupos, ApplicationEventPublisher eventos) {
        this.cupos = cupos;
        this.eventos = eventos;
    }

    /**
     * Reserva el cupo. {@code @Transactional}: leer, marcar y guardar ocurren en una sola transacción;
     * si algo falla, no queda nada a medias.
     */
    @Transactional
    public void reservar(String cupoId, String pacienteId, String centroId, String especialistaId, Actor actor) {
        // Busca el cupo; en este esqueleto, si no existe lo crea con su especialista (no hay pantalla para
        // publicar la agenda).
        Cupo cupo = cupos.findById(cupoId).orElseGet(() -> cupos.save(new Cupo(cupoId, especialistaId)));
        if (cupo.isReservado()) {
            throw new CupoYaReservado(cupoId); // Regla de negocio: un cupo, un paciente → HTTP 409.
        }
        cupo.reservar(pacienteId, centroId); // Cambia el estado en memoria; JPA lo guarda al terminar la transacción (dirty checking).
        // Si dos personas reservan a la vez, el @Version de Cupo hace fallar a la segunda (bloqueo optimista).

        // Evento de dominio: Interconsulta lo oye DESPUÉS del commit (pasa a AGENDADA) y Reportes lo cuenta.
        eventos.publishEvent(new CupoReservado(cupoId, pacienteId, centroId));
        // Evento de auditoría (RF-08): quién reservó qué cupo.
        eventos.publishEvent(new AccesoClinico(actor.id(), "cupo:" + cupoId, "reserva", true));
    }

    // ---- Consultas de atributos para las reglas de acceso (ABAC). Agenda es la dueña de estos datos. ----

    /** Especialista dueño del cupo. */
    @Transactional(readOnly = true)
    public Optional<String> especialistaDe(String cupoId) {
        return cupos.findById(cupoId).map(Cupo::getEspecialista);
    }

    /** Paciente para el que se reservó el cupo. */
    @Transactional(readOnly = true)
    public Optional<String> pacienteDe(String cupoId) {
        return cupos.findById(cupoId).map(Cupo::getPacienteId);
    }

    /** Centro desde el que se reservó el cupo. */
    @Transactional(readOnly = true)
    public Optional<String> centroDe(String cupoId) {
        return cupos.findById(cupoId).map(Cupo::getCentroId);
    }

    /** Especialistas con relación clínica con el paciente: los de sus cupos reservados. */
    @Transactional(readOnly = true)
    public Set<String> especialistasDe(String pacienteId) {
        return atributoDeSusCupos(pacienteId, Cupo::getEspecialista);
    }

    /** Centros en los que se atiende al paciente. */
    @Transactional(readOnly = true)
    public Set<String> centrosDe(String pacienteId) {
        return atributoDeSusCupos(pacienteId, Cupo::getCentroId);
    }

    private Set<String> atributoDeSusCupos(String pacienteId, Function<Cupo, String> atributo) {
        return cupos.findByPacienteId(pacienteId).stream()
                .map(atributo)
                .filter(valor -> valor != null && !valor.isBlank())
                .collect(Collectors.toUnmodifiableSet());
    }
}
