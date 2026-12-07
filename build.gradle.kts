import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.sonarqube.gradle.SonarExtension

plugins {
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.sonarqube)
}

sonar {
    properties {
        property("sonar.projectKey", "CiroFeliu_Taxilane")
        property("sonar.organization", "cirofeliu")
        property("sonar.exclusions", "**/build/generated/**")
    }
}

val testSourceSets = setOf("test", "testFixtures")
val extraSonarTestSourceSets = setOf("testFixtures", "e2eTest")

subprojects {
    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions.allWarningsAsErrors.set(true)
            sourceSets.matching { it.name in testSourceSets }.configureEach {
                languageSettings.optIn("kotlinx.coroutines.ExperimentalCoroutinesApi")
            }
        }
    }
    plugins.withId("org.jetbrains.kotlinx.kover") {
        extensions.configure<KoverProjectExtension> {
            currentProject.sources.excludedSourceSets.addAll("testFixtures", "e2eTest")
            reports.filters.excludes.classes("*\$DefaultImpls")
        }
        extensions.configure<SonarExtension> {
            properties {
                property(
                    "sonar.coverage.jacoco.xmlReportPaths",
                    layout.buildDirectory.file("reports/kover/report.xml").get().asFile.path,
                )
                val extraTestDirs = extensions.getByType<KotlinJvmProjectExtension>().sourceSets
                    .matching { it.name in extraSonarTestSourceSets }
                    .flatMap { it.kotlin.srcDirs }
                    .filter { it.isDirectory }
                if (extraTestDirs.isNotEmpty()) {
                    val testDirs = (properties["sonar.tests"] as? Collection<*>).orEmpty()
                    val existingTestDirs = (testDirs.map { file(it!!) } + extraTestDirs)
                        .filter { it.isDirectory }
                        .distinct()
                    property("sonar.tests", existingTestDirs)
                }
            }
        }
        val koverXmlReportPath = "$path:koverXmlReport"
        rootProject.tasks.named("sonar") {
            dependsOn(koverXmlReportPath)
        }
    }
}
