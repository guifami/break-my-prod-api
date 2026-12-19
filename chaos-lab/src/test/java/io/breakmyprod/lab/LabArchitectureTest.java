package io.breakmyprod.lab;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.breakmyprod.lab.application.port.in.BreakShopUseCase;
import org.junit.jupiter.api.Test;

class LabArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.breakmyprod.lab");

    @Test
    void theCoreKnowsNoFramework() {
        classes().that().resideInAnyPackage("..lab.domain..", "..lab.application..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "..lab.domain..", "..lab.application..").check(CLASSES);
    }

    @Test
    void theShopDoesNotKnowItIsALab() {
        classes().that().resideInAPackage("..lab.shop..").should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "javax.sql..", "org.slf4j..", "..lab.shop..").check(CLASSES);
    }

    @Test
    void languageModelsCannotBreakOrRepairTheShop() {
        noClasses().that().resideInAPackage("..adapter.in.mcp..")
                .should().dependOnClassesThat().areAssignableTo(BreakShopUseCase.class).check(CLASSES);
    }
}
