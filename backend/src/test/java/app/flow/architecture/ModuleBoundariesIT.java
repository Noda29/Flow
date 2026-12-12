package app.flow.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Boundaries between the feature modules of the modular monolith. A module may use another module only through its
 * public {@code application} package (services, views), by listening to its domain events ({@code domain.event})
 * and through the immutable domain values (records, enums) those services and events carry — never its {@code api},
 * {@code infra}, entities or repositories (CLAUDE.md: "модули не лезут в чужие infra и репозитории").
 *
 * <p>When a new feature module appears, add a "{@code onlyThroughApplication}" rule for it below.
 */
@AnalyzeClasses(packages = "app.flow", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesIT {

    // Declared first: the static rules below use it while the class is being initialised.
    /**
     * Immutable values of a domain (records and enums such as {@code Role}, {@code TaskStatus}, {@code MonthProgress})
     * travel through public service signatures and events; entities, ports and repositories do not.
     */
    private static final DescribedPredicate<JavaClass> DOMAIN_VALUE =
            new DescribedPredicate<>("a record or enum of a domain package") {
                @Override
                public boolean test(JavaClass c) {
                    return c.getPackageName().contains(".domain") && (c.isRecord() || c.isEnum());
                }
            };

    @ArchTest
    static final ArchRule top_level_packages_are_free_of_cycles = slices().matching("app.flow.(*)..")
            .should()
            .beFreeOfCycles()
            .because("a cycle between modules would turn the modular monolith into a big ball of mud");

    @ArchTest
    static final ArchRule shared_does_not_depend_on_feature_modules = noClasses()
            .that()
            .resideInAPackage("app.flow.shared..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "app.flow.identity..",
                    "app.flow.learning..",
                    "app.flow.tasks..",
                    "app.flow.analytics..",
                    "app.flow.assistant..",
                    "app.flow.notification..",
                    "app.flow.calendar..",
                    "app.flow.notes..",
                    "app.flow.community..",
                    "app.flow.feed..",
                    "app.flow.dashboard..")
            .because("shared is the bottom layer every module may use, so it must not know about any of them");

    @ArchTest
    static final ArchRule identity_does_not_depend_on_learning = noClasses()
            .that()
            .resideInAPackage("app.flow.identity..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("app.flow.learning..")
            .because("learning depends on identity; identity asks for groups through its own StudyGroupDirectory port");

    @ArchTest
    static final ArchRule identity_is_used_only_through_application = onlyThroughApplication("identity");

    @ArchTest
    static final ArchRule learning_is_used_only_through_application = onlyThroughApplication("learning");

    @ArchTest
    static final ArchRule tasks_is_used_only_through_application = onlyThroughApplication("tasks");

    @ArchTest
    static final ArchRule analytics_is_used_only_through_application = onlyThroughApplication("analytics");

    @ArchTest
    static final ArchRule assistant_is_used_only_through_application = onlyThroughApplication("assistant");

    @ArchTest
    static final ArchRule notification_is_used_only_through_application = onlyThroughApplication("notification");

    @ArchTest
    static final ArchRule calendar_is_used_only_through_application = onlyThroughApplication("calendar");

    @ArchTest
    static final ArchRule notes_is_used_only_through_application = onlyThroughApplication("notes");

    @ArchTest
    static final ArchRule community_is_used_only_through_application = onlyThroughApplication("community");

    @ArchTest
    static final ArchRule feed_is_used_only_through_application = onlyThroughApplication("feed");

    @ArchTest
    static final ArchRule dashboard_is_used_only_through_application = onlyThroughApplication("dashboard");

    private static ArchRule onlyThroughApplication(String module) {
        String root = "app.flow." + module + "..";
        return noClasses()
                .that()
                .resideOutsideOfPackage(root)
                .should()
                .dependOnClassesThat(resideInAPackage(root)
                        .and(not(resideInAPackage("app.flow." + module + ".application..")))
                        .and(not(resideInAPackage("app.flow." + module + ".domain.event..")))
                        .and(not(DOMAIN_VALUE)))
                .as("other modules use " + module + " only through " + module
                        + ".application, its domain events and its domain value types")
                .because("api, infra, entities and repositories of a module are its private details");
    }
}
