package com.redsalud.andina.entrada;

import com.redsalud.andina.acceso.application.AccesoDenegado;
import com.redsalud.andina.agenda.application.CupoYaReservado;
import com.redsalud.andina.teleconsulta.application.EpisodioNoEncontrado;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce las excepciones de los módulos a códigos HTTP, en un solo lugar.
 * {@code @RestControllerAdvice}: aplica a todos los controladores.
 */
@RestControllerAdvice
public class ErroresApi {

    /** Falta el actor, el rol no existe o la política negó la acción → 403 Forbidden (ya quedó auditado). */
    @ExceptionHandler(AccesoDenegado.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Map<String, String> acceso(AccesoDenegado ex) {
        return Map.of("error", ex.getMessage());
    }

    /** El cupo ya estaba tomado → 409 Conflict. */
    @ExceptionHandler(CupoYaReservado.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> cupo(CupoYaReservado ex) {
        return Map.of("error", ex.getMessage());
    }

    /** El episodio no existe → 404 Not Found. */
    @ExceptionHandler(EpisodioNoEncontrado.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> episodio(EpisodioNoEncontrado ex) {
        return Map.of("error", ex.getMessage());
    }
}
