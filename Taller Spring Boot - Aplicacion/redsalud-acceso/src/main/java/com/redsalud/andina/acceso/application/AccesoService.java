package com.redsalud.andina.acceso.application;

import com.redsalud.andina.acceso.politica.Accion;
import com.redsalud.andina.acceso.politica.Autorizacion;
import com.redsalud.andina.acceso.politica.ContextoDelRecurso;
import com.redsalud.andina.acceso.politica.PoliticaDeAcceso;
import com.redsalud.andina.acceso.politica.Rol;
import com.redsalud.andina.acceso.politica.Solicitante;
import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Módulo ACCESO (RF-01): identifica a quien hace la petición y decide si puede hacer lo que pide.
 *
 * <p>Toda negación responde 403 (vía {@link AccesoDenegado} y {@code ErroresApi}) y ANTES publica
 * {@link AccesoClinico} con {@code permitido=false}: Auditoría registra cada intento negado.</p>
 *
 * <p>En este esqueleto la identidad llega en cabeceras (X-Actor, X-Rol, X-Centro, X-Red). En el despliegue
 * real vendría de un token OIDC firmado, y solo cambiaría este módulo: los demás siguen recibiendo un
 * {@link Actor}.</p>
 */
@Service
public class AccesoService {

    private static final String ANONIMO = "anonimo";

    private final ApplicationEventPublisher eventos;

    public AccesoService(ApplicationEventPublisher eventos) {
        this.eventos = eventos;
    }

    /** Valida la identidad y el rol. Sin identidad o con un rol que no existe → 403 auditado. */
    public Actor resolver(String actorId, String rol, String centroId, String redId) {
        if (actorId == null || actorId.isBlank()) {
            throw denegar(ANONIMO, "identidad", "falta quien entra (X-Actor)");
        }
        Rol conocido = Rol.desde(rol)
                .orElseThrow(() -> denegar(actorId, "identidad", "rol inexistente o ausente (X-Rol): " + rol));
        return new Actor(actorId, conocido.name(), vacioSiNulo(centroId), vacioSiNulo(redId));
    }

    /**
     * Punto de CUMPLIMIENTO: pregunta a la política y, si niega, audita y corta con 403. Lo llama la API antes
     * de delegar en el módulo dueño del dato.
     */
    public void autorizar(Actor actor, Accion accion, ContextoDelRecurso recurso) {
        Solicitante quien = new Solicitante(actor.id(), Rol.valueOf(actor.rol()), actor.centroId(), actor.redId());
        Autorizacion decision = PoliticaDeAcceso.autorizar(quien, accion, recurso);
        if (decision instanceof Autorizacion.Denegada denegada) {
            throw denegar(actor.id(), accion.name(), denegada.regla() + ": " + denegada.motivo());
        }
    }

    private AccesoDenegado denegar(String actorId, String recurso, String motivo) {
        eventos.publishEvent(new AccesoClinico(actorId, "acceso:" + recurso, "denegado:" + motivo, false));
        return new AccesoDenegado(motivo);
    }

    private static String vacioSiNulo(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
