package com.redsalud.andina.acceso.politica;

/**
 * El PUNTO DE DECISIÓN (en ABAC, "Policy Decision Point"): ¿puede este solicitante hacer esta acción sobre
 * este recurso? Función pura, sin Spring ni base de datos: misma entrada, misma respuesta.
 *
 * <p>Dos filtros en orden: primero el ROL (RBAC, ¿tiene el permiso?) y después los ATRIBUTOS (ABAC, ¿sobre
 * ESTE recurso?). Si el rol no tiene el permiso, los atributos ni se miran.</p>
 */
public final class PoliticaDeAcceso {

    private PoliticaDeAcceso() {
    }

    public static Autorizacion autorizar(Solicitante quien, Accion accion, ContextoDelRecurso recurso) {
        if (!MatrizDePermisos.permite(quien.rol(), accion)) {
            return new Autorizacion.Denegada("el rol " + quien.rol() + " no puede " + accion + " (" + accion.requisito() + ")",
                    "AC-RBAC");
        }
        return ReglasDeAtributo.evaluar(quien, recurso)
                .<Autorizacion>map(denegada -> denegada)
                .orElseGet(Autorizacion::permitida);
    }
}
