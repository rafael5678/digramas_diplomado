package com.redsalud.andina.acceso.politica;

import static com.redsalud.andina.acceso.politica.Accion.ADJUNTAR_EXAMEN;
import static com.redsalud.andina.acceso.politica.Accion.CERRAR_EPISODIO;
import static com.redsalud.andina.acceso.politica.Accion.CONSULTAR_AUDITORIA;
import static com.redsalud.andina.acceso.politica.Accion.CONSULTAR_REPORTES;
import static com.redsalud.andina.acceso.politica.Accion.FIRMAR_RECETA;
import static com.redsalud.andina.acceso.politica.Accion.LEER_HISTORIAL;
import static com.redsalud.andina.acceso.politica.Accion.PARTICIPAR_TELECONSULTA;
import static com.redsalud.andina.acceso.politica.Accion.RESERVAR_CUPO;
import static com.redsalud.andina.acceso.politica.Accion.SEGUIR_INTERCONSULTAS;
import static com.redsalud.andina.acceso.politica.Accion.SINCRONIZAR;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * RBAC · Qué acciones tiene cada rol. Es la tabla de roles de la SPEC escrita como dato, en UN solo lugar.
 *
 * <p>Lista blanca: lo que no está aquí está denegado. Así "100 % denegado" (gestor en historial, paciente en
 * recetas) no depende de acordarse de prohibirlo: basta con no haberlo permitido.</p>
 */
public final class MatrizDePermisos {

    private static final Map<Rol, Set<Accion>> PERMISOS = new EnumMap<>(Map.of(
            Rol.MEDICO_RURAL, EnumSet.of(RESERVAR_CUPO, ADJUNTAR_EXAMEN, SINCRONIZAR, LEER_HISTORIAL),
            Rol.ESPECIALISTA, EnumSet.of(CERRAR_EPISODIO, FIRMAR_RECETA, LEER_HISTORIAL),
            Rol.GESTOR_RED, EnumSet.of(SEGUIR_INTERCONSULTAS, CONSULTAR_REPORTES),
            Rol.AUDITOR, EnumSet.of(CONSULTAR_AUDITORIA),
            Rol.PACIENTE, EnumSet.of(PARTICIPAR_TELECONSULTA)));

    private MatrizDePermisos() {
    }

    public static boolean permite(Rol rol, Accion accion) {
        return PERMISOS.getOrDefault(rol, Set.of()).contains(accion);
    }

    /** Copia de solo lectura, para documentar y probar la tabla completa. */
    public static Set<Accion> accionesDe(Rol rol) {
        return Set.copyOf(PERMISOS.getOrDefault(rol, Set.of()));
    }
}
