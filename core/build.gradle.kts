import kotlinx.kover.gradle.plugin.dsl.AggregationType
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kover)
    alias(libs.plugins.kotlinSerialization)
    `java-test-fixtures`
}

dependencies {
    api(libs.kotlinx.coroutinesCore)
    implementation(libs.kotlinx.serializationJson)

    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.kotlinx.coroutinesTest)
}

val generatedBuildInfoDir = layout.buildDirectory.dir("generated/buildInfo")

val generateBuildInfo = tasks.register("generateBuildInfo") {
    val appVersion = (findProperty("appVersion") as String?) ?: "0.0.0"
    val outputDir = generatedBuildInfoDir
    inputs.property("appVersion", appVersion)
    outputs.dir(outputDir)
    doLast {
        val packageDir = outputDir.get().asFile.resolve("dev/taxilane")
        packageDir.mkdirs()
        packageDir.resolve("BuildInfo.kt").writeText(
            """
            package dev.taxilane

            object BuildInfo {
                const val VERSION = "$appVersion"
            }

            """.trimIndent(),
        )
    }
}

sourceSets {
    main {
        kotlin.srcDir(generatedBuildInfoDir)
    }
}

tasks.named("compileKotlin") {
    dependsOn(generateBuildInfo)
}

kover {
    reports {
        verify {
            rule("core lines") {
                minBound(100, CoverageUnit.LINE)
            }
            rule("core branches") {
                bound {
                    coverageUnits = CoverageUnit.BRANCH
                    aggregationForGroup = AggregationType.MISSED_COUNT
                    maxValue = 19
                }
            }
        }
    }
}

tasks.named<Test>("test") {
    inputs.files(
        fileTree(rootDir) {
            include("core/src/**/*.kt", "cli/src/**/*.kt", "desktopApp/src/**/*.kt")
            include("*.gradle.kts", "core/*.gradle.kts", "cli/*.gradle.kts", "desktopApp/*.gradle.kts")
            include("core/detekt-baseline-*.xml", "cli/detekt-baseline-*.xml", "desktopApp/detekt-baseline-*.xml")
            include(".github/tests/docs-only.sh")
        },
    )
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("checkedSources")
    val ratchetBaseRef = providers.environmentVariable("RATCHET_BASE_REF")
    inputs.property("ratchetBaseRef", ratchetBaseRef.orElse(""))
    outputs.upToDateWhen { !ratchetBaseRef.isPresent }
    outputs.cacheIf { !ratchetBaseRef.isPresent }
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
