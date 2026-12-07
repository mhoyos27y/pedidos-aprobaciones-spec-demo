pluginManagement {
    // El catálogo de versiones no está disponible en settings: la versión del plugin de
    // toolchains se lee de gradle/libs.versions.toml para no repetirla aquí (Principio IV).
    val foojayVersion =
        file("gradle/libs.versions.toml")
            .readLines()
            .first { it.trim().startsWith("foojay-resolver =") }
            .substringAfter('"')
            .substringBefore('"')
    plugins { id("org.gradle.toolchains.foojay-resolver-convention") version foojayVersion }
}

plugins {
    // Descarga automática del JDK 25 del toolchain cuando no está instalado.
    id("org.gradle.toolchains.foojay-resolver-convention")
}

rootProject.name = "pedidos-aprobaciones"
