package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuildSizeTest {

    private fun assertSizes(size: BuildSize, vararg commands: String) =
        commands.forEach { assertEquals(size, HeavyBuildCommand.sizeOf(it.split(" ")), it) }

    @Test
    fun `compiling one module or running its filtered tests is small`() = assertSizes(
        BuildSize.SMALL,
        "./gradlew :core:compileKotlin :core:compileTestKotlin -q",
        "./gradlew core:compileKotlin :core:classes",
        "./gradlew :core:testClasses -x :core:compileJava",
        "./gradlew :core:test --tests com.example.ParserTest",
        "./gradlew :core:test --tests=com.example.ParserTest",
        "./gradlew :apps:shop:jvmTest --info --tests com.example.ParserTest",
        "./gradlew :core:compileKotlin :core:test --tests com.example.ParserTest --tests com.example.LexerTest",
        "./gradlew :app:compileDebugJavaWithJavac :app:testDebugUnitTest --tests com.example.ParserTest",
        "env JAVA_HOME=/opt/jdk time gradle.bat :core:compileKotlin",
        "JAVA_HOME=/opt/jdk ./gradlew :core:compileKotlin",
    )

    @Test
    fun `light invocations are small`() = assertSizes(
        BuildSize.SMALL,
        "./gradlew --stop",
        "./gradlew dependencies",
        "./gradlew test --dry-run",
        "mvn help:evaluate",
        "xcodebuild -list",
        "swift build --show-bin-path",
    )

    @Test
    fun `any other Gradle build is full`() = assertSizes(
        BuildSize.FULL,
        "./gradlew",
        "./gradlew test",
        "./gradlew compileKotlin",
        "./gradlew :compileKotlin",
        "./gradlew :core:test",
        "./gradlew :core:build",
        "./gradlew :core:test --rerun",
        "./gradlew :core:compileKotlin :cli:compileKotlin",
        "./gradlew :core:compileKotlin compileKotlin",
        "./gradlew :core:compileKotlin :core:koverXmlReport",
        "./gradlew :core:test --tests com.example.ParserTest :core:jvmTest",
        "./gradlew :core:test :core:compileKotlin --tests com.example.ParserTest",
        "./gradlew :core:koverVerify --tests com.example.ParserTest",
        "./gradlew :core:compileKotlin --rerun-tasks",
        "./gradlew :core:compileKotlin --refresh-dependencies",
        "./gradlew --tests com.example.ParserTest test",
    )

    @Test
    fun `tasks that link, optimise or run off the JVM are full`() = assertSizes(
        BuildSize.FULL,
        "./gradlew :app:compileReleaseArtProfile",
        "./gradlew :web:compileProductionExecutableKotlinWasmJs",
        "./gradlew :web:compileProductionLibraryKotlinJs",
        "./gradlew :shared:iosSimulatorArm64Test --tests com.example.ParserTest",
        "./gradlew :web:jsBrowserTest --tests com.example.ParserTest",
        "./gradlew :app:testReport --tests com.example.ParserTest",
        "./gradlew -U :core:compileKotlin",
    )

    @Test
    fun `long-running tasks and continuous builds are full`() = assertSizes(
        BuildSize.FULL,
        "./gradlew :desktopApp:run",
        "./gradlew :desktopApp:hotRun --auto",
        "./gradlew -t :core:compileKotlin",
        "./gradlew --continuous :core:compileKotlin",
    )

    @Test
    fun `other tools and commands are full`() = assertSizes(
        BuildSize.FULL,
        "./mvnw -pl core compile",
        "xcodebuild -scheme App test",
        "swift build",
        "swift package resolve",
        "./scripts/check.sh",
        "time",
    )

    @Test
    fun `a missing or unknown key is a full build`() {
        assertEquals(BuildSize.SMALL, BuildSize.of("small"))
        assertEquals(BuildSize.FULL, BuildSize.of("full"))
        assertEquals(BuildSize.FULL, BuildSize.of("huge"))
        assertEquals(BuildSize.FULL, BuildSize.of(null))
    }

    @Test
    fun `slot amounts read in halves`() {
        assertEquals(listOf("0", "0.5", "1", "1.5"), (0..3).map { SlotAmount(it).text() })
        assertEquals("2,5", SlotAmount(5).text(','))
        assertEquals(SlotAmount(3), SlotAmount(2) + BuildSize.SMALL)
        assertTrue(SlotAmount(2).fills(1))
        assertFalse(SlotAmount(1).fills(1))
        assertTrue(SlotAmount(3).exceeds(1))
        assertFalse(SlotAmount(2).exceeds(1))
    }
}
