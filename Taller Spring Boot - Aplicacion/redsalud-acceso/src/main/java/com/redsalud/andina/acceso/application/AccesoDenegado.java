package com.redsalud.andina.acceso.application;

/**
 * Excepción del módulo Acceso: falta saber quién entra, el rol no existe o la política negó la acción.
 *
 * <p>Es una {@code RuntimeException} para no obligar a declararla en cada método. La capa de entrada
 * ({@code ErroresApi}) la convierte en HTTP 403 Forbidden.</p>
 */
public class AccesoDenegado extends RuntimeException {
    public AccesoDenegado(String mensaje) {
        super(mensaje);
    }
}
