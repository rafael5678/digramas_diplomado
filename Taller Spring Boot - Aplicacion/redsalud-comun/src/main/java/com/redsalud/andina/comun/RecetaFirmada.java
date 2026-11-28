package com.redsalud.andina.comun;

/**
 * EVENTO de dominio: el especialista firmó una receta (RF-05).
 *
 * <p>Queda definido en el contrato común. Hoy la receta sale hacia farmacia por el outbox del
 * módulo Receta (ver {@code MensajeOutbox}), no por este evento en memoria.</p>
 */
public record RecetaFirmada(String recetaId, String episodioId) {}
