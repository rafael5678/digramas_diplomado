package com.redsalud.andina.sincronizacion.aplicacion.puertos.salida;

import com.redsalud.andina.sincronizacion.dominio.EstadoClinico;
import java.util.Optional;

/** PUERTO DE SALIDA · Dónde vive el estado vigente de cada recurso clínico. */
public interface RepositorioEstados {

    Optional<EstadoClinico> buscar(String agregadoId);

    void guardar(EstadoClinico estado);
}
