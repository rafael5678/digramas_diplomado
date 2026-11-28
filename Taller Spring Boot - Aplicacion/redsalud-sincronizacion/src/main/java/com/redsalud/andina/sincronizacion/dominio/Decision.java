package com.redsalud.andina.sincronizacion.dominio;

import java.util.Optional;

/**
 * Lo que una política decide sobre un cambio. Es un tipo {@code sealed}: solo existen estos cuatro casos, y
 * todo {@code switch} sobre una decisión debe tratarlos todos o no compila. Eso reemplaza al
 * {@code boolean}/{@code String} anterior, que no decía QUÉ pasó.
 */
public sealed interface Decision {

    /** Versión del recurso después de la decisión. */
    long versionResultante();

    /** El estado a guardar, solo si la decisión cambió algo (si no, no hay nada que escribir). */
    Optional<EstadoClinico> estadoModificado();

    /** El valor entró sin competir con otro distinto. */
    record Aplicado(EstadoClinico estado) implements Decision {
        public long versionResultante() {
            return estado.version();
        }

        public Optional<EstadoClinico> estadoModificado() {
            return Optional.of(estado);
        }
    }

    /**
     * Había otro valor en el mismo campo. Ganó el más reciente y los DOS quedan registrados.
     *
     * @param estado         estado final (cambia solo si ganó el entrante)
     * @param vigente        valor que tenía el servidor
     * @param entrante       valor que trajo el centro
     * @param ganoElEntrante si el valor del centro reemplazó al vigente
     */
    record Fusionado(EstadoClinico estado, ValorSellado vigente, ValorSellado entrante, boolean ganoElEntrante)
            implements Decision {
        public ValorSellado ganador() {
            return ganoElEntrante ? entrante : vigente;
        }

        public long versionResultante() {
            return estado.version();
        }

        public Optional<EstadoClinico> estadoModificado() {
            return ganoElEntrante ? Optional.of(estado) : Optional.empty();
        }
    }

    /** El valor ya era ese: no hay nada que guardar ni que avisar. */
    record SinCambios(EstadoClinico estado) implements Decision {
        public long versionResultante() {
            return estado.version();
        }

        public Optional<EstadoClinico> estadoModificado() {
            return Optional.empty();
        }
    }

    /** El cambio no se aplica; el recurso queda como estaba. */
    record Rechazado(MotivoRechazo motivo, long versionActual) implements Decision {
        public long versionResultante() {
            return versionActual;
        }

        public Optional<EstadoClinico> estadoModificado() {
            return Optional.empty();
        }
    }
}
