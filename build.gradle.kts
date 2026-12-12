plugins {
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.sonar)
}

allprojects {
    group = "com.muster.mieterstrom"
    version = "0.1.0-SNAPSHOT"
}

sonar {
    properties {
        property("sonar.host.url", "https://sonarcloud.io")
        property("sonar.qualitygate.wait", "true")
        property("sonar.coverage.jacoco.xmlReportPaths", "backend/build/reports/jacoco/test/jacocoTestReport.xml")
        property("sonar.exclusions", "**/build/generated/**,**/frontend/src/api/generated/**")
    }
}
