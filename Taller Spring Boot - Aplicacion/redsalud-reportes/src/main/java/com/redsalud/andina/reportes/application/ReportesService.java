package com.redsalud.andina.reportes.application;

import com.redsalud.andina.comun.CupoReservado;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Módulo REPORTES (RF-10): cifras para el gestor de red, calculadas A PARTIR DE EVENTOS.
 *
 * <p>No consulta las tablas de Agenda: cuenta los eventos {@link CupoReservado} que recibe. Es la idea de
 * un modelo de lectura (lado "Q" de CQRS): los reportes no cargan la base transaccional de otros módulos.</p>
 *
 * <p>Esqueleto: el contador vive en memoria y se reinicia con el proceso.</p>
 */
@Service
public class ReportesService {

    private int cuposReservados;

    // Se ejecuta cada vez que Agenda publica CupoReservado, ANTES del commit de la reserva.
    // Posible mejora: @TransactionalEventListener(AFTER_COMMIT), como Interconsulta, para no contar
    // una reserva que al final se deshizo.
    @EventListener
    public void alReservar(CupoReservado evento) {
        cuposReservados++;
    }

    public int cuposReservados() {
        return cuposReservados;
    }
}
