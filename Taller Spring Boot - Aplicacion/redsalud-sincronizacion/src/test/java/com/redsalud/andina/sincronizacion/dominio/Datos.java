package com.redsalud.andina.sincronizacion.dominio;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Datos de prueba con nombre de negocio, para que cada prueba se lea como la regla que verifica. */
public final class Datos {

    public static final Instant T1 = Instant.parse("2026-11-28T10:00:00Z");
    public static final Instant T2 = Instant.parse("2026-11-28T10:05:00Z");
    public static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);

    private Datos() {
    }

    public static CambioClinico nota(String episodio, String valor, Instant sello) {
        return new CambioClinico(episodio, TipoRecurso.NOTA_CLINICA, "notas", valor, 0, sello);
    }

    public static CambioClinico cupo(String cupo, String estado, long versionBase) {
        return new CambioClinico(cupo, TipoRecurso.CUPO, "estado", estado, versionBase, T1);
    }

    public static LoteSincronizacion lote(String llave, String centro, CambioClinico... cambios) {
        return new LoteSincronizacion(new LlaveIdempotencia(llave), centro, "medico-1", List.of(cambios));
    }

    /** Ids predecibles: evento-1, evento-2, ... */
    public static Supplier<String> ids() {
        AtomicInteger siguiente = new AtomicInteger();
        return () -> "evento-" + siguiente.incrementAndGet();
    }
}
