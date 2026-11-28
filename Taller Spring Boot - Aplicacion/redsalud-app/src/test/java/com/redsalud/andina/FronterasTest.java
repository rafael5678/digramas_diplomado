package com.redsalud.andina;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * Prueba de ARQUITECTURA con ArchUnit: hace cumplir ADR-001 con código, no solo con un documento.
 *
 * <p>Regla: ningún módulo puede importar clases de otro módulo. Si alguien escribe por ejemplo
 * {@code import com.redsalud.andina.agenda...} dentro de Receta, esta prueba falla y el build se rompe.
 * Los módulos solo pueden compartir lo que está en {@code comun} (eventos y Actor).</p>
 *
 * <p>Nota: el paquete {@code entrada} (la API) no está en la lista, porque su trabajo es justamente
 * llamar a todos los módulos.</p>
 */
class FronterasTest {

    // Paquetes de los nueve módulos (".." incluye los subpaquetes).
    private static final String[] OTROS = {
            "com.redsalud.andina.agenda..",
            "com.redsalud.andina.teleconsulta..",
            "com.redsalud.andina.receta..",
            "com.redsalud.andina.interconsulta..",
            "com.redsalud.andina.historial..",
            "com.redsalud.andina.acceso..",
            "com.redsalud.andina.auditoria..",
            "com.redsalud.andina.reportes..",
            "com.redsalud.andina.sincronizacion.."
    };

    @Test
    void unModuloNoImportaElPaqueteDeOtro() {
        // Carga las clases compiladas del proyecto (sin las de prueba).
        JavaClasses clases = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.redsalud.andina");
        // Para cada módulo: sus clases no deben depender de las de ningún otro módulo.
        for (String propio : OTROS) {
            String[] ajenos = java.util.Arrays.stream(OTROS).filter(p -> !p.equals(propio)).toArray(String[]::new);
            noClasses()
                    .that().resideInAPackage(propio)
                    .should().dependOnClassesThat().resideInAnyPackage(ajenos)
                    .check(clases);
        }
    }
}
