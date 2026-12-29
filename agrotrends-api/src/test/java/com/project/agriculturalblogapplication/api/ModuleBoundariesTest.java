package com.project.agriculturalblogapplication.api;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ModuleBoundariesTest {

    private static final String BASE = "com.project.agriculturalblogapplication";

    @Test
    void dependenciesFollowTheModuleBoundaries() {
        var productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);

        slices().matching(BASE + ".(*)..").should().beFreeOfCycles().check(productionClasses);
        classes().that().resideInAPackage(BASE + ".common..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", BASE + ".common..")
                .check(productionClasses);
        noClasses().that().resideOutsideOfPackage(BASE + ".api..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".api..")
                .check(productionClasses);
    }
}
