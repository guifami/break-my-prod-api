package io.breakmyprod.agent.infrastructure;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.domain.incident.Scenario;
import org.junit.jupiter.api.Test;

/** The architecture is a set of tests, not a drawing. */
class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.breakmyprod.agent");

    @Test
    void theDomainDependsOnlyOnTheJdk() {
        classes().that().resideInAPackage("..agent.domain..").should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "..agent.domain..").check(CLASSES);
    }

    @Test
    void theApplicationDependsOnlyOnTheDomain() {
        classes().that().resideInAPackage("..agent.application..").should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "..agent.domain..", "..agent.application..").check(CLASSES);
    }

    @Test
    void drivingAndDrivenAdaptersDoNotKnowEachOther() {
        noClasses().that().resideInAPackage("..adapter.in..").should().dependOnClassesThat()
                .resideInAPackage("..adapter.out..").check(CLASSES);
        noClasses().that().resideInAPackage("..adapter.out..").should().dependOnClassesThat()
                .resideInAPackage("..adapter.in..").check(CLASSES);
    }

    @Test
    void drivenAdaptersAreIndependent() {
        slices().matching("..adapter.out.(*)..").should().notDependOnEachOther().check(CLASSES);
    }

    @Test
    void agentsCannotSeeTheAnswer() {
        noClasses().that().resideInAnyPackage("..adapter.out.llm..", "..adapter.out.rules..")
                .or().haveSimpleNameEndingWith("Agent")
                .or().haveSimpleName("InvestigationBrief")
                .or().haveSimpleName("DiagnosisPanel")
                .should().dependOnClassesThat().areAssignableTo(Scenario.class).check(CLASSES);
    }

    @Test
    void agentsCannotTouchTheRunningSystem() {
        noClasses().that().resideInAnyPackage("..adapter.out.llm..", "..adapter.out.rules..")
                .should().dependOnClassesThat().areAssignableTo(ChaosControl.class).check(CLASSES);
    }
}
