package com.redsalud.andina.entrada;

import com.redsalud.andina.acceso.application.AccesoService;
import com.redsalud.andina.acceso.politica.Accion;
import com.redsalud.andina.acceso.politica.ContextoDelRecurso;
import com.redsalud.andina.agenda.application.AgendaService;
import com.redsalud.andina.auditoria.application.AuditoriaService;
import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.historial.api.HistorialConsulta;
import com.redsalud.andina.historial.application.AdaptadorHistorial;
import com.redsalud.andina.interconsulta.application.InterconsultaService;
import com.redsalud.andina.receta.application.RecetaService;
import com.redsalud.andina.reportes.application.ReportesService;
import com.redsalud.andina.teleconsulta.application.EpisodioNoEncontrado;
import com.redsalud.andina.teleconsulta.application.TeleconsultaService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * LA ÚNICA PUERTA DE ENTRADA: todos los endpoints REST del sistema.
 *
 * <p>ADR-001: "la API no tiene esquema; recibe la petición y la entrega al dueño". Cada endpoint sigue los
 * mismos tres pasos:</p>
 * <ol>
 *   <li><b>Identificar</b> al actor (Acceso).</li>
 *   <li><b>Autorizar</b> la acción: la API reúne los atributos del recurso preguntando a los módulos dueños
 *       (Agenda, Teleconsulta) y Acceso decide con su política RBAC + ABAC (docs/SPEC-acceso.md). Si niega:
 *       403 y queda en Auditoría.</li>
 *   <li><b>Delegar</b> en el módulo dueño del dato.</li>
 * </ol>
 * <p>En el vocabulario de ABAC esta clase es el "punto de cumplimiento"; la política es el "punto de
 * decisión"; los módulos consultados son los "puntos de información".</p>
 *
 * <p>La sincronización offline ({@code POST /api/sync}) está en {@link SincronizacionApi}.</p>
 */
@RestController
@RequestMapping("/api")
public class EntradaApi {

    private final AccesoService acceso;
    private final AgendaService agenda;
    private final TeleconsultaService teleconsulta;
    private final RecetaService receta;
    private final AdaptadorHistorial historial;
    private final InterconsultaService interconsultas;
    private final ReportesService reportes;
    private final AuditoriaService auditoria;
    private final String redDeEsteDespliegue;

    public EntradaApi(AccesoService acceso, AgendaService agenda, TeleconsultaService teleconsulta,
                      RecetaService receta, AdaptadorHistorial historial, InterconsultaService interconsultas,
                      ReportesService reportes, AuditoriaService auditoria,
                      @Value("${redsalud.red.id:red-andina}") String redDeEsteDespliegue) {
        this.acceso = acceso;
        this.agenda = agenda;
        this.teleconsulta = teleconsulta;
        this.receta = receta;
        this.historial = historial;
        this.interconsultas = interconsultas;
        this.reportes = reportes;
        this.auditoria = auditoria;
        this.redDeEsteDespliegue = redDeEsteDespliegue;
    }

    /** RF-02 · Reservar un cupo. MEDICO_RURAL, solo para su propio centro (AC-01). */
    @PostMapping("/agenda/cupos/{id}/reservas")
    public Map<String, String> reservar(@PathVariable String id, @RequestBody Map<String, String> cuerpo,
                                        @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        String centro = cuerpo.getOrDefault("centroId", actor.centroId());
        acceso.autorizar(actor, Accion.RESERVAR_CUPO, ContextoDelRecurso.ninguno().delCentro(centro));

        agenda.reservar(id, cuerpo.getOrDefault("pacienteId", ""), centro,
                cuerpo.getOrDefault("especialistaId", "especialista"), actor);
        return Map.of("cupoId", id, "estado", "reservado");
    }

    /** RF-03 · Cerrar la teleconsulta. ESPECIALISTA dueño del cupo (AC-02). */
    @PostMapping("/teleconsulta/episodios/{id}/cierre")
    public Map<String, String> cerrar(@PathVariable String id, @RequestBody Map<String, String> cuerpo,
                                      @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        // Si el episodio ya existe manda SU cupo (el del cuerpo se ignora: así nadie cierra un episodio ajeno
        // mandando el id de un cupo propio). El del cuerpo solo vale para un episodio nuevo.
        String cupo = teleconsulta.cupoDe(id).orElse(cuerpo.getOrDefault("cupoId", ""));
        acceso.autorizar(actor, Accion.CERRAR_EPISODIO,
                ContextoDelRecurso.ninguno().conEspecialistas(comoConjunto(agenda.especialistaDe(cupo))));

        teleconsulta.cerrar(id, cupo, actor);
        return Map.of("episodioId", id, "estado", "cerrado");
    }

    /** RF-03 · Ver la teleconsulta en la que participa. PACIENTE, solo la suya (AC-04). */
    @GetMapping("/teleconsulta/episodios/{id}")
    public Map<String, String> verTeleconsulta(@PathVariable String id, @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.PARTICIPAR_TELECONSULTA,
                ContextoDelRecurso.ninguno().delPaciente(teleconsulta.cupoDe(id).flatMap(agenda::pacienteDe)));

        String estado = teleconsulta.estadoDe(id).orElseThrow(() -> new EpisodioNoEncontrado(id));
        return Map.of("episodioId", id, "estado", estado);
    }

    /** RF-04 · Adjuntar un examen. MEDICO_RURAL del centro donde se reservó el cupo (AC-01). */
    @PostMapping("/teleconsulta/episodios/{id}/examenes")
    public ResponseEntity<Map<String, String>> adjuntarExamen(@PathVariable String id,
                                                              @RequestBody Map<String, String> cuerpo,
                                                              @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.ADJUNTAR_EXAMEN, ContextoDelRecurso.ninguno()
                .conCentros(comoConjunto(teleconsulta.cupoDe(id).flatMap(agenda::centroDe))));

        String examen = teleconsulta.adjuntarExamen(id, cuerpo.getOrDefault("nombre", "examen"), actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("examenId", examen, "episodioId", id));
    }

    /** RF-05 · Firmar una receta. ESPECIALISTA dueño del cupo del episodio (AC-02). */
    @PostMapping("/recetas")
    public Map<String, String> firmar(@RequestBody Map<String, String> cuerpo, @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        String episodio = cuerpo.getOrDefault("episodioId", "");
        acceso.autorizar(actor, Accion.FIRMAR_RECETA, ContextoDelRecurso.ninguno()
                .conEspecialistas(comoConjunto(teleconsulta.cupoDe(episodio).flatMap(agenda::especialistaDe))));

        String id = receta.firmar(episodio, actor);
        return Map.of("recetaId", id, "estado", "firmada");
    }

    /**
     * RF-06 · Historial clínico, a través de la capa anticorrupción del legado. MEDICO_RURAL de un centro donde
     * se atiende al paciente (AC-01) o ESPECIALISTA que lo atiende (AC-02). Gestor y paciente: siempre 403.
     * La cabecera X-Data-Freshness dice si el dato es FRESCO, LEGADO o VENCIDO (degradación sin error 500).
     */
    @GetMapping("/historial/{pacienteId}")
    public ResponseEntity<Map<String, String>> historial(@PathVariable String pacienteId,
                                                         @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.LEER_HISTORIAL, ContextoDelRecurso.ninguno()
                .delPaciente(Optional.of(pacienteId))
                .conCentros(agenda.centrosDe(pacienteId))
                .conEspecialistas(agenda.especialistasDe(pacienteId)));

        HistorialConsulta consulta = historial.consultar(pacienteId, actor); // También audita la lectura.
        return ResponseEntity.ok()
                .header("X-Data-Freshness", consulta.frescura())
                .body(Map.of("pacienteId", pacienteId, "resumen", consulta.resumen()));
    }

    /** RF-07 · Seguimiento de una interconsulta. GESTOR_RED de esta red (AC-03). */
    @GetMapping("/interconsultas/{cupoId}")
    public Map<String, String> seguirInterconsulta(@PathVariable String cupoId, @RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.SEGUIR_INTERCONSULTAS, ContextoDelRecurso.ninguno().deLaRed(redDeEsteDespliegue));

        return Map.of("cupoId", cupoId, "estado", interconsultas.estadoDe(cupoId));
    }

    /** RF-08 · Reporte de auditoría. Solo AUDITOR. */
    @GetMapping("/auditoria")
    public List<AccesoClinico> consultarAuditoria(@RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.CONSULTAR_AUDITORIA, ContextoDelRecurso.ninguno());

        return auditoria.accesos();
    }

    /** RF-10 · Indicadores de la red. GESTOR_RED de esta red (AC-03). */
    @GetMapping("/reportes")
    public Map<String, Object> reportes(@RequestHeader HttpHeaders cabeceras) {
        Actor actor = Identidad.de(acceso, cabeceras);
        acceso.autorizar(actor, Accion.CONSULTAR_REPORTES, ContextoDelRecurso.ninguno().deLaRed(redDeEsteDespliegue));

        return Map.of("red", redDeEsteDespliegue, "cuposReservados", reportes.cuposReservados());
    }

    private static Set<String> comoConjunto(Optional<String> valor) {
        return valor.filter(texto -> !texto.isBlank()).map(Set::of).orElse(Set.of());
    }
}
