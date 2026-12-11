package app.flow.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Layers inside every feature module: {@code api → application → domain ← infra}. Arrows point to what a layer may
 * use; the domain sits in the middle and depends on none of the others (infra implements the domain's ports).
 */
@AnalyzeClasses(packages = "app.flow", importOptions = ImportOption.DoNotIncludeTests.class)
class LayerRulesIT {

    @ArchTest
    static final ArchRule domain_depends_on_no_other_layer = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..api..", "..application..", "..infra..")
            .because("the domain is the core: everything depends on it, it depends on nothing");

    @ArchTest
    static final ArchRule application_does_not_depend_on_api_or_infra = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..api..", "..infra..")
            .because("services talk to storage through domain ports, and know nothing about HTTP");

    @ArchTest
    static final ArchRule api_does_not_depend_on_infra = noClasses()
            .that()
            .resideInAPackage("..api..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..infra..")
            .because("controllers go through application services, never straight to repositories");

    @ArchTest
    static final ArchRule infra_does_not_depend_on_api = noClasses()
            .that()
            .resideInAPackage("..infra..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..api..")
            .because("adapters implement ports; HTTP DTOs are not their concern");
}
