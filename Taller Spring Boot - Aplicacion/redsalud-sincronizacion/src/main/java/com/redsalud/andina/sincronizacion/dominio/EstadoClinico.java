package com.redsalud.andina.sincronizacion.dominio;

import static java.util.Objects.requireNonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * AGREGADO · Estado vigente de un recurso clínico en el servidor.
 *
 * <p>Inmutable: aplicar un valor devuelve un estado NUEVO con la versión + 1. Así una decisión nunca
 * modifica a escondidas el estado que otra parte del código está leyendo.</p>
 *
 * @param version versión de negocio; los centros la mandan como {@code versionBase}
 */
public record EstadoClinico(String agregadoId, TipoRecurso tipo, long version, Map<String, ValorSellado> campos) {

    public EstadoClinico {
        Textos.exigir(agregadoId, "agregadoId");
        requireNonNull(tipo, "tipo");
        campos = Map.copyOf(campos);
        if (version < 0) {
            throw new IllegalArgumentException("la versión no puede ser negativa");
        }
    }

    /** Un recurso que el servidor todavía no conoce: versión 0 y sin campos. */
    public static EstadoClinico nuevo(String agregadoId, TipoRecurso tipo) {
        return new EstadoClinico(agregadoId, tipo, 0, Map.of());
    }

    public Optional<ValorSellado> valorDe(String campo) {
        return Optional.ofNullable(campos.get(campo));
    }

    public EstadoClinico conValor(String campo, ValorSellado valor) {
        Map<String, ValorSellado> nuevos = new HashMap<>(campos);
        nuevos.put(campo, valor);
        return new EstadoClinico(agregadoId, tipo, version + 1, nuevos);
    }
}
