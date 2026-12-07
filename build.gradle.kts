import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort

plugins {
    java
    jacoco
    checkstyle
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.spotless)
    alias(libs.plugins.spotbugs)
}

group = "pe.pedidosaprobaciones"
version = "0.1.0-SNAPSHOT"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(libs.versions.java.get()) }
}

repositories { mavenCentral() }

dependencies {
    implementation(platform(libs.spring.boot.dependencies))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.security.oauth2.resource.server)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.spring.boot.starter.opentelemetry)
    implementation(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.archunit.junit5)
    testImplementation(libs.swagger.request.validator.mockmvc)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// --- Contrato OpenAPI (Principio I): código generado en build/, nunca versionado ni editado ---
val generatedOpenApiDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName = "spring"
    inputSpec = layout.projectDirectory.file("api/openapi/pedidos-v1.yaml")
    outputDir = generatedOpenApiDir
    apiPackage = "pe.pedidosaprobaciones.pedidos.infrastructure.adapter.in.rest.api"
    modelPackage = "pe.pedidosaprobaciones.pedidos.infrastructure.adapter.in.rest.model"
    generateApiTests = false
    generateModelTests = false
    generateApiDocumentation = false
    generateModelDocumentation = false
    configOptions =
        mapOf(
            "interfaceOnly" to "true",
            "useSpringBoot4" to "true",
            "useJackson3" to "true",
            "generateJsonIncludeAnnotations" to "false",
            "generateJsonSetterNullsAnnotations" to "false",
            "useJakartaEe" to "true",
            "useBeanValidation" to "true",
            "performBeanValidation" to "false",
            "openApiNullable" to "false",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "documentationProvider" to "none",
            "annotationLibrary" to "none",
            "dateLibrary" to "java8",
            "sourceFolder" to "src/main/java",
        )
}

sourceSets { main { java { srcDir(generatedOpenApiDir.map { it.dir("src/main/java") }) } } }

tasks.compileJava { dependsOn(tasks.openApiGenerate) }

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

// --- Pruebas (Principio II) ---
// Las pruebas de rendimiento (SC-008) van en una tarea propia para no volver intermitente `check`.
tasks.test {
    useJUnitPlatform { excludeTags("rendimiento") }
    finalizedBy(tasks.jacocoTestReport)
}

val performanceTest by
    tasks.registering(Test::class) {
        description = "Pruebas de rendimiento (@Tag(\"rendimiento\"), SC-008)."
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        testClassesDirs = sourceSets.test.get().output.classesDirs
        classpath = sourceSets.test.get().runtimeClasspath
        useJUnitPlatform { includeTags("rendimiento") }
        shouldRunAfter(tasks.test)
    }

// --- Cobertura (Principio II): >= 90 % en domain/application y >= 80 % global ---
jacoco { toolVersion = libs.versions.jacoco.get() }

val codigoGenerado =
    listOf("**/adapter/in/rest/api/**", "**/adapter/in/rest/model/**", "org/openapitools/**")

val clasesSinGenerado =
    files(sourceSets.main.get().output.classesDirs).asFileTree.matching { exclude(codigoGenerado) }

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    classDirectories.setFrom(clasesSinGenerado)
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    classDirectories.setFrom(clasesSinGenerado)
    violationRules {
        rule {
            element = "PACKAGE"
            includes = listOf("pe.pedidosaprobaciones.*.domain*", "pe.pedidosaprobaciones.*.application*")
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
        }
        rule {
            element = "BUNDLE"
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

// --- Formato y análisis estático (Principio VIII) ---
spotless {
    java {
        target("src/**/*.java")
        googleJavaFormat(libs.versions.google.java.format.get())
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

checkstyle {
    toolVersion = libs.versions.checkstyle.get()
    configFile = file("config/checkstyle/checkstyle.xml")
    isIgnoreFailures = false
    maxWarnings = 0
}

tasks.withType<Checkstyle>().configureEach {
    exclude { it.file.path.contains("${File.separator}generated${File.separator}") }
}

spotbugs {
    toolVersion = libs.versions.spotbugs.tool.get()
    effort = Effort.DEFAULT
    reportLevel = Confidence.MEDIUM
    excludeFilter = file("config/spotbugs/exclude.xml")
}

tasks.spotbugsMain {
    reports.create("html") { required = true }
    reports.create("xml") { required = true }
}

tasks.spotbugsTest { enabled = false }

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification, tasks.spotlessCheck)
}

// --- Empaquetado: un único jar ejecutable para la imagen Docker ---
tasks.bootJar { archiveFileName = "app.jar" }

tasks.jar { enabled = false }
