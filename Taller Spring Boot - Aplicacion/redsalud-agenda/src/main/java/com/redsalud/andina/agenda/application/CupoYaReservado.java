package com.redsalud.andina.agenda.application;

/** El cupo ya tiene paciente. {@code ErroresApi} la convierte en HTTP 409 Conflict. */
public class CupoYaReservado extends RuntimeException {
    public CupoYaReservado(String cupoId) {
        super("el cupo " + cupoId + " ya fue tomado");
    }
}
