package com.redsalud.andina;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prueba de ARQUITECTURA de las capas del módulo Sincronización (SPEC, sección 6) y de la política de acceso
 * (SPEC-acceso, sección 5). Si alguien importa Spring o JPA donde no corresponde, el build se rompe.
 */
class CapasSincronizacionTest {

    private static final String DOMINIO = "com.redsalud.andina.sincronizacion.dominio..";
    private static final String APLICACION = "com.redsalud.andina.sincronizacion.aplicacion..";
    private static final String INFRAESTRUCTURA = "com.redsalud.andina.sincronizacion.infraestructura..";
    private static final String POLITICA_DE_ACCESO = "com.redsalud.andina.acceso.politica..";

    private static final JavaClasses CLASES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.redsalud.andina");

    @Test
    @DisplayName("El dominio es Java puro: no conoce aplicación, infraestructura ni frameworks")
    void elDominioEsJavaPuro() {
        classes().that().resideInAPackage(DOMINIO)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMINIO)
                .check(CLASES);
    }

    @Test
    @DisplayName("La aplicación solo conoce el dominio: ni Spring, ni JPA, ni la infraestructura")
    void laAplicacionSoloConoceElDominio() {
        classes().that().resideInAPackage(APLICACION)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMINIO, APLICACION)
                .check(CLASES);
    }

    @Test
    @DisplayName("La política de acceso (RBAC + ABAC) también es Java puro: se prueba sin Spring")
    void laPoliticaDeAccesoEsJavaPura() {
        classes().that().resideInAPackage(POLITICA_DE_ACCESO)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", POLITICA_DE_ACCESO)
                .check(CLASES);
    }

    @Test
    @DisplayName("Nadie fuera de la infraestructura depende de ella (se llega por los puertos)")
    void laInfraestructuraNoSeUsaDirecto() {
        noClasses().that().resideOutsideOfPackage(INFRAESTRUCTURA)
                .should().dependOnClassesThat().resideInAPackage(INFRAESTRUCTURA)
                .check(CLASES);
    }
}
