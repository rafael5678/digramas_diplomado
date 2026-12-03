package com.redsalud.andina.comun;

/**
 * EVENTO de dominio: Teleconsulta cerró un episodio.
 *
 * <p>Lo escucha Interconsulta para pasar su estado a ATENDIDA. Teleconsulta no sabe que
 * Interconsulta existe: solo publica el hecho. Esa es la gracia del monolito modular con eventos.</p>
 */
public record ConsultaCerrada(String episodioId, String cupoId) {}
