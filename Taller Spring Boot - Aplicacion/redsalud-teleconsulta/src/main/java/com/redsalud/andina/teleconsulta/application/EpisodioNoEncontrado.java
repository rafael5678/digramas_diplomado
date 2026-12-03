package com.redsalud.andina.teleconsulta.application;

/** Se pidió operar sobre un episodio que no existe. La API lo traduce a 404. */
public class EpisodioNoEncontrado extends RuntimeException {

    public EpisodioNoEncontrado(String episodioId) {
        super("no existe el episodio " + episodioId);
    }
}
