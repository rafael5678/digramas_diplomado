package com.redsalud.andina.sincronizacion.dominio;

import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;

/**
 * Convierte una decisión en los eventos que debe producir. Cada caso dice explícitamente qué se avisa:
 * {@code SinCambios} produce una lista vacía, así nunca se publica un evento sin contenido.
 */
final class FabricaDeEventos {

    private final Supplier<String> ids;

    FabricaDeEventos(Supplier<String> ids) {
        this.ids = ids;
    }

    List<EventoClinico> eventosDe(Decision decision, CambioClinico cambio, LoteSincronizacion lote, Instant ahora) {
        return switch (decision) {
            case Decision.Aplicado aplicado -> List.of(aplicado(cambio, lote, aplicado.versionResultante(), ahora));
            case Decision.Fusionado fusion when fusion.ganoElEntrante() ->
                    List.of(aplicado(cambio, lote, fusion.versionResultante(), ahora), conflicto(fusion, cambio, lote, ahora));
            case Decision.Fusionado fusion -> List.of(conflicto(fusion, cambio, lote, ahora));
            case Decision.SinCambios sinCambios -> List.of();
            case Decision.Rechazado rechazo -> List.of(new EventoClinico.CambioRechazado(ids.get(), cambio.agregadoId(),
                    cambio.tipo(), cambio.campo(), rechazo.motivo(), cambio.versionBase(), rechazo.versionActual(),
                    lote.actorId(), ahora));
        };
    }

    private EventoClinico aplicado(CambioClinico cambio, LoteSincronizacion lote, long version, Instant ahora) {
        return new EventoClinico.CambioAplicado(ids.get(), cambio.agregadoId(), cambio.tipo(), cambio.campo(),
                cambio.valor(), version, lote.centroId(), lote.actorId(), ahora);
    }

    private EventoClinico conflicto(Decision.Fusionado fusion, CambioClinico cambio, LoteSincronizacion lote, Instant ahora) {
        return new EventoClinico.ConflictoResuelto(ids.get(), cambio.agregadoId(), cambio.campo(),
                fusion.vigente().valor(), fusion.entrante().valor(), fusion.ganador().valor(), lote.actorId(), ahora);
    }
}
