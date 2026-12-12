package com.muster.mieterstrom;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final String BASE = "com.muster.mieterstrom";
    private static final List<String> FEATURES = List.of("auth", "metering", "billing", "account", "content");

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
    }

    @Test
    void meteringMustNotDependOnBillingOrAuth() {
        noClasses()
                .that()
                .resideInAPackage(BASE + ".metering..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(BASE + ".billing..", BASE + ".auth..")
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    @Test
    void billingMustNotDependOnAuthOrWeb() {
        noClasses()
                .that()
                .resideInAPackage(BASE + ".billing..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(BASE + ".auth..", BASE + ".web..")
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    @Test
    void sharedMustNotDependOnAnyFeatureOrWeb() {
        noClasses()
                .that()
                .resideInAPackage(BASE + ".shared..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE + ".auth..",
                        BASE + ".metering..",
                        BASE + ".billing..",
                        BASE + ".account..",
                        BASE + ".content..",
                        BASE + ".web..")
                .check(productionClasses);
    }

    @Test
    void featuresMayOnlyUseOtherFeaturesThroughTheirApiPackage() {
        for (String source : FEATURES) {
            for (String target : FEATURES) {
                if (source.equals(target)) {
                    continue;
                }
                noClasses()
                        .that()
                        .resideInAPackage(BASE + "." + source + "..")
                        .should()
                        .dependOnClassesThat(resideInAPackage(BASE + "." + target + "..")
                                .and(not(resideInAPackage(BASE + "." + target + ".api.."))))
                        .allowEmptyShould(true)
                        .check(productionClasses);
            }
        }
    }

    @Test
    void controllersLiveInWebPackage() {
        classes()
                .that()
                .haveSimpleNameEndingWith("Controller")
                .should()
                .resideInAPackage(BASE + ".web..")
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    @Test
    void domainTypesMustNotDependOnSpringWebJpaOrJackson() {
        noClasses()
                .that()
                .resideInAPackage(BASE + "..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework.web..",
                        "jakarta.persistence..",
                        "com.fasterxml.jackson..",
                        "tools.jackson..")
                .allowEmptyShould(true)
                .check(productionClasses);
    }
}
