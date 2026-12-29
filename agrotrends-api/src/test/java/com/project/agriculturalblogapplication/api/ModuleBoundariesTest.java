package com.project.agriculturalblogapplication.api;

import com.project.agriculturalblogapplication.common.model.AuditFields;
import com.project.agriculturalblogapplication.common.model.AuditModel;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import lombok.Generated;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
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
        noClasses().that().resideOutsideOfPackage(BASE + ".identity..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".identity.internal..")
                .check(productionClasses);
        var auditModels = equivalentTo(AuditFields.class).or(equivalentTo(AuditModel.class));
        var commonDependencies = resideInAnyPackage("java..", BASE + ".common..");
        classes().that().resideInAPackage(BASE + ".common..").and(not(auditModels))
                .should().onlyDependOnClassesThat(commonDependencies)
                .check(productionClasses);
        classes().that(auditModels).should().onlyDependOnClassesThat(commonDependencies
                        .or(resideInAnyPackage("jakarta.persistence", "org.springframework.data.annotation"))
                        .or(equivalentTo(Generated.class))
                        .or(equivalentTo(AuditingEntityListener.class)))
                .check(productionClasses);
        noClasses().that().resideOutsideOfPackage(BASE + ".api..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".api..")
                .check(productionClasses);
    }
}
