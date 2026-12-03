package com.redsalud.andina.acceso.politica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La tabla de roles de docs/SPEC-acceso.md, probada celda por celda. */
class PoliticaDeAccesoTest {

    /** La tabla de la SPEC, copiada aquí a propósito: si alguien cambia la matriz, esta prueba lo delata. */
    private static final Map<Rol, Set<Accion>> TABLA_DE_LA_SPEC = Map.of(
            Rol.MEDICO_RURAL, EnumSet.of(Accion.RESERVAR_CUPO, Accion.ADJUNTAR_EXAMEN, Accion.SINCRONIZAR, Accion.LEER_HISTORIAL),
            Rol.ESPECIALISTA, EnumSet.of(Accion.CERRAR_EPISODIO, Accion.FIRMAR_RECETA, Accion.LEER_HISTORIAL),
            Rol.GESTOR_RED, EnumSet.of(Accion.SEGUIR_INTERCONSULTAS, Accion.CONSULTAR_REPORTES),
            Rol.AUDITOR, EnumSet.of(Accion.CONSULTAR_AUDITORIA),
            Rol.PACIENTE, EnumSet.of(Accion.PARTICIPAR_TELECONSULTA));

    private static Solicitante solicitante(Rol rol) {
        return new Solicitante("u-1", rol, "centro-3", "red-andina");
    }

    /** Un recurso cuyos atributos calzan con {@link #solicitante}: aísla la parte RBAC. */
    private static final ContextoDelRecurso PROPIO = ContextoDelRecurso.ninguno()
            .delCentro("centro-3").delPaciente(Optional.of("u-1")).deLaRed("red-andina").conEspecialistas(Set.of("u-1"));

    @Test
    @DisplayName("AC-RBAC · Las 50 combinaciones rol × acción coinciden con la tabla de la SPEC")
    void tablaCompleta() {
        List<String> diferencias = new ArrayList<>();
        for (Rol rol : Rol.values()) {
            for (Accion accion : Accion.values()) {
                boolean esperado = TABLA_DE_LA_SPEC.get(rol).contains(accion);
                boolean obtenido = PoliticaDeAcceso.autorizar(solicitante(rol), accion, PROPIO).esPermitida();
                if (esperado != obtenido) {
                    diferencias.add(rol + " " + accion + ": esperado " + esperado);
                }
            }
        }
        assertEquals(List.of(), diferencias);
    }

    @Test
    @DisplayName("AC-RBAC · Gestor y paciente: 100 % denegados en historial y recetas")
    void denegacionesTotales() {
        for (Rol rol : List.of(Rol.GESTOR_RED, Rol.PACIENTE)) {
            for (Accion accion : List.of(Accion.LEER_HISTORIAL, Accion.FIRMAR_RECETA)) {
                Autorizacion.Denegada negada = assertInstanceOf(Autorizacion.Denegada.class,
                        PoliticaDeAcceso.autorizar(solicitante(rol), accion, PROPIO));
                assertEquals("AC-RBAC", negada.regla());
            }
        }
    }

    @Test
    @DisplayName("AC-01 · El médico rural no actúa sobre otro centro, ni sin decir el suyo")
    void medicoSoloSuCentro() {
        Solicitante medico = solicitante(Rol.MEDICO_RURAL);
        Solicitante sinCentro = new Solicitante("u-1", Rol.MEDICO_RURAL, "", "");

        assertTrue(PoliticaDeAcceso.autorizar(medico, Accion.RESERVAR_CUPO, ContextoDelRecurso.ninguno().delCentro("centro-3")).esPermitida());
        assertFalse(PoliticaDeAcceso.autorizar(medico, Accion.RESERVAR_CUPO, ContextoDelRecurso.ninguno().delCentro("centro-9")).esPermitida());
        assertFalse(PoliticaDeAcceso.autorizar(sinCentro, Accion.SINCRONIZAR, ContextoDelRecurso.ninguno()).esPermitida());
    }

    @Test
    @DisplayName("AC-02 · El especialista solo actúa con relación clínica")
    void especialistaConRelacion() {
        Solicitante especialista = new Solicitante("esp-1", Rol.ESPECIALISTA, "", "");

        assertTrue(PoliticaDeAcceso.autorizar(especialista, Accion.FIRMAR_RECETA,
                ContextoDelRecurso.ninguno().conEspecialistas(Set.of("esp-1"))).esPermitida());
        Autorizacion.Denegada negada = assertInstanceOf(Autorizacion.Denegada.class, PoliticaDeAcceso.autorizar(
                especialista, Accion.FIRMAR_RECETA, ContextoDelRecurso.ninguno().conEspecialistas(Set.of("esp-2"))));
        assertEquals("AC-02", negada.regla());
    }

    @Test
    @DisplayName("AC-03 · El gestor solo ve su red")
    void gestorSoloSuRed() {
        assertTrue(PoliticaDeAcceso.autorizar(solicitante(Rol.GESTOR_RED), Accion.CONSULTAR_REPORTES,
                ContextoDelRecurso.ninguno().deLaRed("red-andina")).esPermitida());
        assertFalse(PoliticaDeAcceso.autorizar(solicitante(Rol.GESTOR_RED), Accion.CONSULTAR_REPORTES,
                ContextoDelRecurso.ninguno().deLaRed("red-sur")).esPermitida());
    }

    @Test
    @DisplayName("AC-04 · El paciente solo entra a lo suyo; si no se sabe de quién es, se deniega")
    void pacienteSoloLoSuyo() {
        Solicitante paciente = new Solicitante("p-1", Rol.PACIENTE, "", "");

        assertTrue(PoliticaDeAcceso.autorizar(paciente, Accion.PARTICIPAR_TELECONSULTA,
                ContextoDelRecurso.ninguno().delPaciente(Optional.of("p-1"))).esPermitida());
        assertFalse(PoliticaDeAcceso.autorizar(paciente, Accion.PARTICIPAR_TELECONSULTA,
                ContextoDelRecurso.ninguno().delPaciente(Optional.of("p-2"))).esPermitida());
        assertFalse(PoliticaDeAcceso.autorizar(paciente, Accion.PARTICIPAR_TELECONSULTA, ContextoDelRecurso.ninguno()).esPermitida());
    }

    @Test
    @DisplayName("Un rol inexistente no se reconoce")
    void rolInexistente() {
        assertEquals(Optional.empty(), Rol.desde("SUPERUSUARIO"));
        assertEquals(Optional.of(Rol.AUDITOR), Rol.desde("auditor"));
    }
}
