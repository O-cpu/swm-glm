import java.time.Instant
import java.util.Properties

plugins {
    java
    jacoco
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.spotless)
    alias(libs.plugins.openapi.generator)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get().toInt())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.yaml:snakeyaml")
    implementation(libs.bouncycastle.provider)
    implementation(libs.springdoc.webmvc.ui)
    implementation(libs.pdfbox)

    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation(libs.archunit.junit5)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

springBoot {
    buildInfo()
}

val openapiSpecFile = rootProject.layout.projectDirectory.file("openapi/openapi.yaml")
val openapiGenDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName.set("spring")
    inputSpec.set(openapiSpecFile.asFile.absolutePath)
    outputDir.set(openapiGenDir.map { it.asFile.absolutePath })
    apiPackage.set("com.muster.mieterstrom.web.api")
    modelPackage.set("com.muster.mieterstrom.web.dto")
    configOptions.set(
        mapOf(
            "interfaceOnly" to "true",
            "useSpringBoot3" to "true",
            "useJakartaEe" to "true",
            "openApiNullable" to "false",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "documentationProvider" to "none",
            "annotationLibrary" to "none",
            "dateLibrary" to "java8",
            "useResponseEntity" to "true",
        ),
    )
}

val copyOpenApiSpec = tasks.register<Copy>("copyOpenApiSpec") {
    from(openapiSpecFile)
    into(layout.buildDirectory.dir("generated-resources/openapi/openapi"))
}

// Native git task generating git.properties so both SHA-1 and SHA-256 git repositories work cleanly
// (and Docker builds without .git / git binary fall back cleanly to build-arg env vars).
val gitOutputDir = layout.buildDirectory.dir("generated-resources/git")
val hasGitRepo = rootProject.file(".git").exists()
val gitCommitAbbrev = providers.environmentVariable("GIT_COMMIT")
    .orElse(
        if (hasGitRepo) {
            providers.exec {
                commandLine("git", "rev-parse", "--short", "HEAD")
                workingDir = rootProject.projectDir
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim().ifEmpty { "unknown" } }
        } else {
            providers.provider { "unknown" }
        },
    )
val gitCommitTime = providers.environmentVariable("GIT_COMMIT_TIME")
    .orElse(
        if (hasGitRepo) {
            providers.exec {
                commandLine("git", "show", "-s", "--format=%cI", "HEAD")
                workingDir = rootProject.projectDir
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim().ifEmpty { Instant.now().toString() } }
        } else {
            providers.provider { Instant.now().toString() }
        },
    )
val gitBranch = providers.environmentVariable("GIT_BRANCH")
    .orElse(
        if (hasGitRepo) {
            providers.exec {
                commandLine("git", "rev-parse", "--abbrev-ref", "HEAD")
                workingDir = rootProject.projectDir
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim().ifEmpty { "unknown" } }
        } else {
            providers.provider { "unknown" }
        },
    )

val generateGitProperties = tasks.register("generateGitProperties") {
    val outDir = gitOutputDir
    val commit = gitCommitAbbrev
    val commitTime = gitCommitTime
    val branch = gitBranch
    inputs.property("commit", commit)
    inputs.property("commitTime", commitTime)
    inputs.property("branch", branch)
    outputs.dir(outDir)
    doLast {
        val dir = outDir.get().asFile
        dir.mkdirs()
        val props = Properties().apply {
            setProperty("git.commit.id.abbrev", commit.get())
            setProperty("git.commit.time", commitTime.get())
            setProperty("git.branch", branch.get())
        }
        dir.resolve("git.properties").outputStream().use { props.store(it, "Generated by Gradle") }
    }
}

sourceSets.named("main") {
    java.srcDir(openapiGenDir.map { it.dir("src/main/java") })
    resources.srcDir(generateGitProperties)
    resources.srcDir(copyOpenApiSpec.map { it.destinationDir.parentFile })
}

tasks.named("compileJava") {
    dependsOn(tasks.named("openApiGenerate"))
}

spotless {
    java {
        target("src/**/*.java")
        palantirJavaFormat(libs.versions.palantirJavaFormat.get())
        removeUnusedImports()
        formatAnnotations()
    }
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.withType<Test> {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
    }
    classDirectories.setFrom(
        files(
            classDirectories.files.map {
                fileTree(it) {
                    // Everything OpenAPI Generator writes (interfaces, DTOs, its EnumConverterConfiguration).
                    exclude("com/muster/mieterstrom/web/api/**", "com/muster/mieterstrom/web/dto/**", "org/openapitools/**")
                }
            },
        ),
    )
}
