package app.flow.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;

/**
 * The domain is plain Java: no Spring, no web, no persistence API beyond the {@code jakarta.persistence} annotations.
 * Entities protect their invariants themselves, so they expose behaviour instead of setters.
 */
@AnalyzeClasses(packages = "app.flow", importOptions = ImportOption.DoNotIncludeTests.class)
class DomainPurityIT {

    @ArchTest
    static final ArchRule domain_uses_only_java_and_jpa_annotations = classes()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "jakarta.persistence..", "app.flow..domain..")
            .because("the domain must be testable without Spring and must not change when frameworks do");

    @ArchTest
    static final ArchRule entities_live_in_domain =
            classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..domain..");

    @ArchTest
    static final ArchRule entities_are_not_lombok_data = classes()
            .that()
            .areAnnotatedWith(Entity.class)
            .should()
            .notBeAnnotatedWith("lombok.Data")
            .because("@Data generates public setters and breaks equals/hashCode for JPA entities");

    @ArchTest
    static final ArchRule entities_have_no_public_setters = methods()
            .that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Entity.class)
            .and()
            .haveNameMatching("set[A-Z].*")
            .should()
            .notBePublic()
            .because("state changes go through behaviour methods that check invariants")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entities_are_proxyable = classes()
            .that()
            .areAnnotatedWith(Entity.class)
            .should()
            .notHaveModifier(JavaModifier.FINAL)
            .andShould(haveProtectedNoArgConstructor())
            .because("Hibernate creates entities through a no-arg constructor and subclasses them for lazy proxies");

    @ArchTest
    static final ArchRule entity_fields_are_not_final = fields().that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Entity.class)
            .and()
            .areNotStatic()
            .should()
            .notHaveModifier(JavaModifier.FINAL)
            .because("Hibernate writes fields directly when loading an entity");

    private static ArchCondition<JavaClass> haveProtectedNoArgConstructor() {
        return new ArchCondition<>("have a protected no-arg constructor") {
            @Override
            public void check(JavaClass entity, ConditionEvents events) {
                boolean ok = entity.tryGetConstructor()
                        .map(c -> c.getModifiers().contains(JavaModifier.PROTECTED))
                        .orElse(false);
                if (!ok) {
                    events.add(SimpleConditionEvent.violated(
                            entity, entity.getName() + " has no protected no-arg constructor"));
                }
            }
        };
    }
}
