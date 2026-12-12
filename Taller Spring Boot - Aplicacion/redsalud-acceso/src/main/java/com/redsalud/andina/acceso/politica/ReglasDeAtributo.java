package com.redsalud.andina.acceso.politica;

import java.util.Optional;

/**
 * ABAC · La segunda condición: además de tener el permiso, el atributo del solicitante debe calzar con el del
 * recurso. Cada regla es una función pura que devuelve el motivo de la negación, o vacío si se cumple.
 * Estas reglas complementan la matriz RBAC: un rol permitido todavía puede
 * quedar limitado al centro, paciente, especialista o red del recurso.
 */
final class ReglasDeAtributo {

    private ReglasDeAtributo() {
    }

    /** Elige la regla por rol. El {@code switch} es exhaustivo: un rol nuevo obliga a decidir su regla. */
    static Optional<Autorizacion.Denegada> evaluar(Solicitante quien, ContextoDelRecurso recurso) {
        return switch (quien.rol()) {
            case MEDICO_RURAL -> soloSuCentro(quien, recurso);
            case ESPECIALISTA -> soloConRelacion(quien, recurso);
            case GESTOR_RED -> soloSuRed(quien, recurso);
            case PACIENTE -> soloLoSuyo(quien, recurso);
            case AUDITOR -> Optional.empty(); // Sin atributo: la matriz ya le prohíbe toda escritura clínica.
        };
    }

    /** AC-01 · El médico rural actúa solo sobre su centro. */
    private static Optional<Autorizacion.Denegada> soloSuCentro(Solicitante quien, ContextoDelRecurso recurso) {
        if (quien.centroId().isEmpty()) {
            return denegar("el médico rural debe indicar su centro (X-Centro)", "AC-01");
        }
        boolean ajeno = !recurso.centros().isEmpty() && !recurso.centros().contains(quien.centroId());
        return ajeno ? denegar("el recurso pertenece a otro centro", "AC-01") : Optional.empty();
    }

    /** AC-02 · El especialista actúa solo sobre pacientes y cupos con los que tiene relación clínica. */
    private static Optional<Autorizacion.Denegada> soloConRelacion(Solicitante quien, ContextoDelRecurso recurso) {
        return recurso.especialistas().contains(quien.id())
                ? Optional.empty()
                : denegar("el especialista no tiene relación clínica con este paciente o cupo", "AC-02");
    }

    /** AC-03 · El gestor solo ve su red asignada. */
    private static Optional<Autorizacion.Denegada> soloSuRed(Solicitante quien, ContextoDelRecurso recurso) {
        if (quien.redId().isEmpty()) {
            return denegar("el gestor debe indicar su red (X-Red)", "AC-03");
        }
        boolean ajena = recurso.redId().filter(red -> !red.equals(quien.redId())).isPresent();
        return ajena ? denegar("el recurso pertenece a otra red", "AC-03") : Optional.empty();
    }

    /** AC-04 · El paciente solo accede a lo que es suyo. Si no se sabe de quién es, se deniega. */
    private static Optional<Autorizacion.Denegada> soloLoSuyo(Solicitante quien, ContextoDelRecurso recurso) {
        return recurso.pacienteId().filter(quien.id()::equals).isPresent()
                ? Optional.empty()
                : denegar("el paciente solo puede acceder a lo suyo", "AC-04");
    }

    private static Optional<Autorizacion.Denegada> denegar(String motivo, String regla) {
        return Optional.of(new Autorizacion.Denegada(motivo, regla));
    }
}
