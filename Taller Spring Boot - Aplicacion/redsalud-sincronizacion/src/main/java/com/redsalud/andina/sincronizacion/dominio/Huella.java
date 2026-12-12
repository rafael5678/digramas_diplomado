package com.redsalud.andina.sincronizacion.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.stream.Collectors;

/**
 * VALUE OBJECT · Resumen SHA-256 del CONTENIDO de un lote.
 *
 * <p>Se guarda junto a la llave. En un reintento permite distinguir dos casos que la llave sola confunde:
 * el mismo lote reenviado (misma huella → misma respuesta) y una llave reutilizada con otro contenido
 * (otra huella → 422). Sin huella, el segundo caso devolvería la respuesta de un lote ajeno.</p>
 */
public record Huella(String hex) {

    public Huella {
        // La huella debe ser un SHA-256 hexadecimal para poder comparar
        // de forma determinista el contenido de un lote reenviado.
        if (hex == null || !hex.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("la huella debe ser un SHA-256 en hexadecimal");
        }
    }

    /**
     * Función pura: el mismo lote produce siempre la misma huella. No incluye la llave (es lo que se
     * compara) ni el actor (otro usuario del mismo centro puede reenviar el mismo lote).
     */
    public static Huella de(LoteSincronizacion lote) {
        // Se construye una representación canónica: mismo centro y mismos
        // cambios producen siempre la misma huella, sin depender del formato JSON.
        String canonico = lote.centroId() + "\n" + lote.cambios().stream()
                .map(CambioClinico::canonico)
                .collect(Collectors.joining("\n"));
        return new Huella(sha256(canonico));
    }

    private static String sha256(String texto) {
        // SHA-256 evita guardar el payload completo en la llave de idempotencia
        // y permite detectar si una misma llave fue reutilizada con otro contenido.
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException imposible) {
            throw new IllegalStateException("toda JVM trae SHA-256", imposible);
        }
    }
}
