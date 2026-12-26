import dev.detekt.gradle.Detekt
import dev.detekt.gradle.DetektCreateBaselineTask
import dev.detekt.gradle.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.sonarqube.gradle.SonarExtension

plugins {
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.sonarqube)
}

val herdrPluginManifest = providers.fileContents(layout.projectDirectory.file("integrations/herdr/herdr-plugin.toml")).asText

fun declaredAppVersion(): String? =
    Regex("""(?m)^\s*version\s*=\s*"(\d+\.\d+\.\d+)"""").find(herdrPluginManifest.orNull.orEmpty())?.groupValues?.get(1)

sonar {
    properties {
        declaredAppVersion()?.let { property("sonar.projectVersion", it) }
        property("sonar.projectKey", "CiroFeliu_Taxilane")
        property("sonar.organization", "cirofeliu")
        property("sonar.exclusions", "**/build/generated/**")
        property("sonar.cpd.exclusions", "**/dev/taxilane/ui/i18n/**,**/dev/taxilane/cli/CliHelp.kt")
        property("sonar.coverage.exclusions", ".github/**")
    }
}

val sonarDumpProperty = providers.systemProperty("sonar.scanner.internal.dumpToFile")

tasks.named("sonar") {
    val dumpPath = sonarDumpProperty
    doFirst {
        dumpPath.orNull?.let { File(it).delete() }
    }
}

tasks.register("sonarConfigCheck") {
    group = "verification"
    description = "Fails when SonarQube's configuration dump names a source or test path that doesn't exist, has no version or passes no detekt reports for a module."
    mustRunAfter("sonar")
    val dumpPath = sonarDumpProperty
    doLast {
        val path = dumpPath.orNull
            ?: throw GradleException("Run it after sonar with -Dsonar.scanner.internal.dumpToFile=<file>.")
        val dump = File(path)
        if (!dump.isFile) {
            throw GradleException("SonarQube's scanner wrote no configuration to $path.")
        }
        val properties = java.util.Properties().apply { dump.inputStream().use { load(it) } }
        fun values(key: String): List<String> =
            properties.getProperty(key).orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val prefixes = listOf("") + values("sonar.modules").map { "$it." }
        val unchecked = prefixes.filter { properties.getProperty("${it}sonar.sources") == null }
        if (unchecked.isNotEmpty()) {
            throw GradleException("SonarQube's configuration has no sonar.sources for: " + unchecked.joinToString { it.ifEmpty { "the root project" } })
        }
        val missing = prefixes.flatMap { prefix ->
            val baseDir = File(properties.getProperty("${prefix}sonar.projectBaseDir") ?: ".")
            listOf("sonar.sources", "sonar.tests").flatMap { name ->
                values("$prefix$name")
                    .filter { !File(it).let { file -> if (file.isAbsolute) file else baseDir.resolve(it) }.exists() }
                    .map { "$prefix$name: $it" }
            }
        }
        if (missing.isNotEmpty()) {
            throw GradleException("SonarQube's configuration names paths that don't exist:\n" + missing.joinToString("\n"))
        }
        val withoutDetekt = values("sonar.modules").filter { values("$it.sonar.kotlin.detekt.reportPaths").isEmpty() }
        if (withoutDetekt.isNotEmpty()) {
            throw GradleException("SonarQube's configuration passes no detekt reports for: ${withoutDetekt.joinToString()}. Run it with -Ptaxilane.detektFullReports=true.")
        }
        val version = properties.getProperty("sonar.projectVersion")
        if (version == null || !Regex("""\d+\.\d+\.\d+""").matches(version)) {
            throw GradleException("SonarQube's configuration needs an X.Y.Z sonar.projectVersion, found: ${version ?: "none"}. It's read from integrations/herdr/herdr-plugin.toml.")
        }
    }
}

val testSourceSets = setOf("test", "testFixtures")
val extraSonarTestSourceSets = setOf("testFixtures", "e2eTest")

val detektFullReports = providers.gradleProperty("taxilane.detektFullReports").map(String::toBoolean).getOrElse(false)

fun detektSourceSet(taskName: String, prefix: String): String? =
    taskName.removePrefix(prefix).takeIf { taskName.startsWith(prefix) && it.isNotEmpty() && !it.endsWith("SourceSet") }
        ?.replaceFirstChar { it.lowercase() }

subprojects {
    plugins.withId("org.jetbrains.kotlin.jvm") {
        apply(plugin = "dev.detekt")
        extensions.configure<DetektExtension> {
            buildUponDefaultConfig.set(true)
            parallel.set(true)
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
            baseline.set(file("detekt-baseline.xml"))
        }
        val freshBaselines = layout.buildDirectory.dir("detekt/fresh-baselines")
        tasks.withType<DetektCreateBaselineTask>().configureEach {
            detektSourceSet(name, "detektBaseline")?.let { sourceSet ->
                baseline.set(freshBaselines.map { it.file("detekt-baseline-$sourceSet.xml") })
            }
        }
        val sourceSetDetektTasks = tasks.withType<Detekt>().matching { detektSourceSet(it.name, "detekt") != null }
        if (detektFullReports) {
            sourceSetDetektTasks.configureEach {
                baseline.set(provider { null })
                ignoreFailures.set(true)
                basePath.set(projectDir.path)
            }
            extensions.configure<SonarExtension> {
                properties {
                    val reports = sourceSetDetektTasks.toList().filter { !it.source.isEmpty }.map { it.reports.checkstyle.outputLocation.get().asFile.path }
                    property("sonar.kotlin.detekt.reportPaths", reports)
                }
            }
        }
        rootProject.tasks.named("sonar") {
            mustRunAfter(sourceSetDetektTasks)
        }
        tasks.register("detektAll") {
            group = "verification"
            description = "Runs detekt with type resolution on every source set."
            dependsOn(sourceSetDetektTasks)
        }
        tasks.named<Detekt>("detekt") {
            enabled = false
            dependsOn("detektAll")
        }
        tasks.named("check") {
            dependsOn("detektBaselineCheck")
        }
        tasks.register("detektBaselineCheck") {
            group = "verification"
            description = "Fails when a committed detekt baseline holds entries no current finding matches."
            val creators = tasks.withType<DetektCreateBaselineTask>().matching { detektSourceSet(it.name, "detektBaseline") != null }
            dependsOn(creators)
            val fresh = freshBaselines.map { it.asFile }
            val committed = layout.projectDirectory.asFile
            val moduleName = project.name
            doLast {
                val id = Regex("<ID>(.*?)</ID>")
                fun baselineIds(file: File): Set<String> =
                    if (file.isFile) id.findAll(file.readText()).map { it.groupValues[1] }.toSet() else emptySet()
                val stale = committed.listFiles().orEmpty()
                    .filter { it.name.startsWith("detekt-baseline-") && it.name.endsWith(".xml") }
                    .sortedBy { it.name }
                    .flatMap { file ->
                        val current = baselineIds(fresh.get().resolve(file.name))
                        (baselineIds(file) - current).sorted().map { "$moduleName/${file.name}: $it" }
                    }
                if (stale.isNotEmpty()) {
                    throw GradleException("Remove the baseline entries no finding matches any more:\n" + stale.joinToString("\n"))
                }
            }
        }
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
