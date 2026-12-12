plugins {
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.git.properties) apply false
    alias(libs.plugins.sonar) apply false
}

allprojects {
    group = "com.muster.mieterstrom"
    version = "0.1.0-SNAPSHOT"
}
