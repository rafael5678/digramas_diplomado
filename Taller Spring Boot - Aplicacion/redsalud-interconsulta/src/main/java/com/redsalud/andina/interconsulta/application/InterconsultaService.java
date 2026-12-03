package com.redsalud.andina.interconsulta.application;

import com.redsalud.andina.comun.ConsultaCerrada;
import com.redsalud.andina.comun.CupoReservado;
import com.redsalud.andina.interconsulta.persistence.Interconsulta;
import com.redsalud.andina.interconsulta.persistence.InterconsultaRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Módulo INTERCONSULTA (RF-07): lleva el estado SOLICITADA → AGENDADA → ATENDIDA → CERRADA.
 *
 * <p>No tiene endpoint propio: avanza REACCIONANDO a eventos de otros módulos. Agenda y Teleconsulta
 * no saben que este módulo existe. Esto ataca el problema del caso: hoy se pierde el 38 % de las
 * interconsultas porque nadie lleva su estado.</p>
 */
@Service
public class InterconsultaService {

    private final InterconsultaRepositorio repositorio;

    public InterconsultaService(InterconsultaRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * Cuando Agenda reserva un cupo, la interconsulta pasa a AGENDADA.
     *
     * <ul>
     *   <li>{@code @TransactionalEventListener(AFTER_COMMIT)}: solo se ejecuta si la reserva del cupo
     *       quedó CONFIRMADA en la base. Si la reserva falla y se deshace, este código no corre: nunca
     *       habrá una interconsulta AGENDADA con un cupo que no existe.</li>
     *   <li>{@code REQUIRES_NEW}: abre una transacción nueva y propia, porque la de Agenda ya terminó.
     *       Cada módulo escribe sus datos en su transacción.</li>
     * </ul>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alReservar(CupoReservado evento) {
        // Busca la interconsulta de ese cupo; si no existe, la crea como SOLICITADA (usa el id del cupo).
        Interconsulta actual = repositorio.findByCupoId(evento.cupoId())
                .orElseGet(() -> new Interconsulta(evento.cupoId(), "SOLICITADA"));
        actual.marcar("AGENDADA", evento.cupoId()); // SOLICITADA → AGENDADA
        repositorio.save(actual);
    }

    /** Cuando Teleconsulta cierra el episodio, la interconsulta pasa a ATENDIDA. Mismo patrón que arriba. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCerrar(ConsultaCerrada evento) {
        // Solo avanza si existe una interconsulta para ese cupo; si no, no hace nada.
        repositorio.findByCupoId(evento.cupoId()).ifPresent(actual -> {
            actual.marcar("ATENDIDA", evento.cupoId()); // AGENDADA → ATENDIDA
            repositorio.save(actual);
        });
    }

    /** Consulta de lectura: estado actual de la interconsulta de un cupo (SOLICITADA si no hay registro). */
    public String estadoDe(String cupoId) {
        return repositorio.findByCupoId(cupoId).map(Interconsulta::getEstado).orElse("SOLICITADA");
    }
}
