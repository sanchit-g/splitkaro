package com.splitter;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/**
 * Enforces the layering agreed for the project (Dependency Inversion in practice):
 * web → application → domain, with infrastructure implementing application ports.
 */
@AnalyzeClasses(packages = "com.splitter", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule layers = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Web").definedBy("com.splitter.web..")
            .layer("Application").definedBy("com.splitter.application..")
            .layer("Domain").definedBy("com.splitter.domain..")
            .layer("Infrastructure").definedBy("com.splitter.infrastructure..")
            .whereLayer("Web").mayNotBeAccessedByAnyLayer()
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Web", "Infrastructure")
            .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer();

    @ArchTest
    static final ArchRule domainIsFrameworkFree = noClasses()
            .that().resideInAPackage("com.splitter.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "jakarta.servlet..",
                    "com.openai..", "tools.jackson..", "com.fasterxml.jackson..")
            .because("the domain must stay plain Java so it is easy to test and reason about");

    @ArchTest
    static final ArchRule applicationDoesNotKnowVendors = noClasses()
            .that().resideInAPackage("com.splitter.application..")
            .should().dependOnClassesThat().resideInAnyPackage("com.openai..", "jakarta.servlet..")
            .because("vendor SDKs live behind ports in infrastructure");

    @ArchTest
    static final ArchRule noFieldInjection = noClasses()
            .should().dependOnClassesThat().haveFullyQualifiedName(
                    "org.springframework.beans.factory.annotation.Autowired")
            .because("use constructor injection with final fields");
}
