package com.hardcore.orders.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.SliceRule;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;

/**
 * Enforces the hexagonal dependency rule across every module: {@code adapters -> application -> domain}.
 * Nothing points outward. These rules exist from day one; they are expected to pass trivially while
 * modules are empty and to start catching real violations as code appears.
 *
 * <p>Base package is scoped to this project so third-party classes on the classpath are ignored.
 */
@AnalyzeClasses(
        packages = "com.hardcore.orders",
        importOptions = {ImportOption.DoNotIncludeTests.class})
class HexagonalArchitectureTest {

    private static final String DOMAIN = "com.hardcore.orders.domain..";
    private static final String APPLICATION = "com.hardcore.orders.application..";
    private static final String ADAPTERS = "com.hardcore.orders.adapters..";

    @ArchTest
    static final ArchRule domain_depends_on_nothing_internal =
            noClasses()
                    .that()
                    .resideInAPackage(DOMAIN)
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(APPLICATION, ADAPTERS)
                    .because("the domain is the core and must not know about outer layers");

    @ArchTest
    static final ArchRule domain_is_free_of_frameworks =
            noClasses()
                    .that()
                    .resideInAPackage(DOMAIN)
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "com.fasterxml.jackson..")
                    .because("the domain module must stay pure Java 21 (no Spring, JPA or Jackson)");

    @ArchTest
    static final ArchRule application_does_not_depend_on_adapters =
            noClasses()
                    .that()
                    .resideInAPackage(APPLICATION)
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage(ADAPTERS)
                    .because("use cases depend on ports, not on their adapter implementations");

    @ArchTest
    static final ArchRule application_is_free_of_spring =
            noClasses()
                    .that()
                    .resideInAPackage(APPLICATION)
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("org.springframework..")
                    .because("the application layer wires through ports, not Spring");

    @ArchTest
    static final SliceRule adapters_do_not_depend_on_each_other =
            SlicesRuleDefinition.slices()
                    .matching("com.hardcore.orders.adapters.(*).(*)..")
                    .should()
                    .notDependOnEachOther()
                    .because("adapters integrate through application ports, never directly");

    @ArchTest
    static final SliceRule no_cycles_between_modules =
            SlicesRuleDefinition.slices()
                    .matching("com.hardcore.orders.(*)..")
                    .should()
                    .beFreeOfCycles();
}
