package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class HeavyBuildCommandTest {

    private fun builds(command: String) = HeavyBuildCommand.unwrappedBuilds(command)

    private fun flagged(command: String) = builds(command).map { it.command }

    @Test
    fun `heavy builds of every tool are flagged`() {
        assertEquals(listOf("./gradlew test koverVerify"), flagged("./gradlew test koverVerify"))
        assertEquals(listOf("gradle build"), flagged("gradle build"))
        assertEquals(listOf("mvn -q verify"), flagged("mvn -q verify"))
        assertEquals(listOf("./mvnw package"), flagged("./mvnw package"))
        assertEquals(listOf("xcodebuild -scheme App test"), flagged("xcodebuild -scheme App test"))
        assertEquals(listOf("swift build"), flagged("swift build"))
        assertEquals(listOf("swift -v test"), flagged("swift -v test"))
        assertEquals(listOf("./gradlew"), flagged("./gradlew"))
    }

    @Test
    fun `only the build segment of a compound command is flagged`() {
        assertEquals(listOf("mvn -q verify"), flagged("cd app && mvn -q verify"))
        assertEquals(
            listOf("./gradlew koverVerify"),
            flagged("taxilane build run -- ./gradlew test && ./gradlew koverVerify | tail -5"),
        )
        assertEquals(listOf("./gradlew test"), flagged("(./gradlew test)"))
    }

    @Test
    fun `launchers, assignments, paths, quotes and Windows suffixes are seen through`() {
        assertEquals(
            listOf(UnwrappedBuild(listOf("JAVA_HOME=/opt/jdk"), "time nice ./gradlew test")),
            builds("JAVA_HOME=/opt/jdk time nice ./gradlew test"),
        )
        assertEquals(listOf("env nohup command exec /usr/local/bin/mvn install"), flagged("env nohup command exec /usr/local/bin/mvn install"))
        assertEquals(listOf("\"./gradlew\" 'test'"), flagged("\"./gradlew\" 'test'"))
        assertEquals(listOf("gradlew.bat build"), flagged("gradlew.bat build"))
        assertEquals(listOf("C:\\tools\\mvn.cmd package"), flagged("C:\\tools\\mvn.cmd package"))
        assertEquals(listOf("GRADLEW.EXE build"), flagged("GRADLEW.EXE build"))
    }

    @Test
    fun `wrapped builds aren't flagged`() {
        assertEquals(emptyList(), flagged("taxilane build run -- xcodebuild -scheme App test"))
        assertEquals(emptyList(), flagged("FOO=1 taxilane build run --wait-timeout 5 -- ./gradlew test"))
    }

    @Test
    fun `light invocations aren't flagged`() {
        listOf(
            "./gradlew --stop",
            "./gradlew --status",
            "gradle --version",
            "gradle -v",
            "./gradlew help",
            "./gradlew -q tasks help",
            "mvn --version",
            "./mvnw -v",
            "xcodebuild -version",
            "xcodebuild -list",
            "xcodebuild -showsdks",
            "xcodebuild -showdestinations -scheme App",
            "xcodebuild -showBuildSettings",
            "swift package resolve",
            "swift --version",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
    }

    @Test
    fun `Gradle invocations that only read the build aren't flagged`() {
        listOf(
            "./gradlew --help",
            "gradle -h",
            "./gradlew test koverVerify --dry-run",
            "./gradlew -m build",
            "./gradlew projects",
            "./gradlew -q properties",
            "./gradlew properties --property version",
            "./gradlew :core:dependencies --configuration runtimeClasspath",
            "./gradlew core:dependencyInsight --dependency okio --configuration compileClasspath",
            "./gradlew buildEnvironment",
            "./gradlew javaToolchains",
            "./gradlew :core:outgoingVariants --variant apiElements",
            "./gradlew :core:resolvableConfigurations",
            "./gradlew :core:tasks --group verification :cli:help",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
    }

    @Test
    fun `reports next to a build and options used as values are flagged`() {
        listOf(
            "./gradlew dependencies build",
            "./gradlew :core:dependencies :core:test",
            "./gradlew test --args \"-m\"",
            "./gradlew test --tests --help",
            "./gradlew printDependencies",
        ).forEach { assertEquals(listOf(it), flagged(it), it) }
    }

    @Test
    fun `Maven invocations that only read the build aren't flagged`() {
        listOf(
            "mvn --help",
            "./mvnw -h",
            "./mvnw -q help:evaluate -Dexpression=project.version -DforceStdout",
            "mvn help:effective-pom help:active-profiles",
            "mvn -pl core dependency:tree",
            "mvn dependency:tree > >(tee tree.txt)",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
    }

    @Test
    fun `Maven builds next to a report are flagged`() {
        listOf(
            "mvn",
            "mvn -q",
            "mvn help:evaluate verify",
            "mvn dependency:tree package",
            "mvn dependency:go-offline",
            "mvn -f help:evaluate",
        ).forEach { assertEquals(listOf(it), flagged(it), it) }
    }

    @Test
    fun `Xcode and Swift invocations that only read the build aren't flagged`() {
        listOf(
            "xcodebuild -showTestPlans -scheme App",
            "xcodebuild -help",
            "xcodebuild -usage",
            "swift build --show-bin-path",
            "swift build -c release --show-bin-path",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
        assertEquals(listOf("swift test --show-bin-path"), flagged("swift test --show-bin-path"))
    }

    @Test
    fun `commands that only mention a tool aren't flagged`() {
        assertEquals(emptyList(), flagged("grep -r gradle docs"))
        assertEquals(emptyList(), flagged("echo xcodebuild"))
        assertEquals(emptyList(), flagged("cat build.gradle.kts"))
        assertEquals(emptyList(), flagged("FOO=1"))
        assertEquals(emptyList(), flagged(""))
        assertEquals(emptyList(), flagged("time"))
    }

    @Test
    fun `separators inside quotes don't start a command`() {
        assertEquals(emptyList(), flagged("grep -nE \"mvnw|gradle\" README.md"))
        assertEquals(emptyList(), flagged("grep -nE 'mvn|gradle' README.md"))
        assertEquals(emptyList(), flagged("gh pr create --title Fix --body 'Run `./mvnw test` to check.'"))
        assertEquals(emptyList(), flagged("git commit -m \"Fix\n\nmvn verify passes\""))
        assertEquals(emptyList(), flagged("echo \"say \\\"; ./gradlew test\\\"\""))
        assertEquals(emptyList(), flagged("echo a\\;./gradlew test"))
        assertEquals(emptyList(), flagged("echo \"(./gradlew test)\""))
    }

    @Test
    fun `heredoc bodies aren't read as commands`() {
        assertEquals(emptyList(), flagged("git commit -F - <<'EOF'\nFix\n\n./gradlew test passes\nEOF"))
        assertEquals(emptyList(), flagged("gh pr create --body \"\$(cat <<'EOF'\nRun ./mvnw verify\nEOF\n)\""))
        assertEquals(emptyList(), flagged("cat <<EOF > notes.md\n./mvnw verify\nEOF"))
        assertEquals(emptyList(), flagged("cat <<-\"END\"\n\t./gradlew build\n\tEND"))
        assertEquals(emptyList(), flagged("cat <<EOF\n./gradlew build"))
        assertEquals(listOf("./gradlew test"), flagged("cat <<EOF\nnotes\nEOF\n./gradlew test"))
    }

    @Test
    fun `builds next to quoted text are still flagged`() {
        assertEquals(listOf("./mvnw verify"), flagged("echo \"a;b\" && ./mvnw verify"))
        assertEquals(listOf("./gradlew test"), flagged("echo 'x|y' | true; ./gradlew test"))
        assertEquals(listOf("./gradlew build"), flagged("echo \$(./gradlew build)"))
        assertEquals(listOf("./gradlew build"), flagged("echo `./gradlew build`"))
        assertEquals(listOf("mvn verify"), flagged("cd app || exit 1\nmvn verify"))
        assertEquals(listOf("./mvnw test"), flagged("gh pr create --body \"Result: `./mvnw test`\""))
        assertEquals(listOf("./gradlew -q printSize"), flagged("echo \"size \$(./gradlew -q printSize)\""))
        assertEquals(listOf("./gradlew test"), flagged("# don't run in parallel\n./gradlew test"))
        assertEquals(listOf("./gradlew test"), flagged("echo \$((1<<4))\n./gradlew test"))
        assertEquals(listOf("./gradlew :\$m:test"), flagged("for m in a b; do ./gradlew :\$m:test; done"))
        assertEquals(listOf("./mvnw verify"), flagged("{ ./mvnw verify; }"))
        assertEquals(listOf("mvn verify"), flagged("if true; then mvn verify; fi"))
        assertEquals(listOf("./gradlew test"), flagged("cat <<EOF\r\nnotes\r\nEOF\r\n./gradlew test"))
        assertEquals(listOf(UnwrappedBuild(listOf("FOO=\"a b\""), "./gradlew test")), builds("FOO=\"a b\" ./gradlew test"))
    }

    @Test
    fun `redirections stay in the build segment`() {
        assertEquals(listOf("./mvnw -q test 2>&1"), flagged("./mvnw -q test 2>&1 | tail -30"))
        assertEquals(
            listOf("./gradlew test --console=plain > test.log 2>&1"),
            flagged("./gradlew test --console=plain > test.log 2>&1; echo done"),
        )
        assertEquals(listOf("./gradlew test >&2"), flagged("./gradlew test >&2"))
        assertEquals(listOf("./gradlew test 2>>err.log"), flagged("./gradlew test 2>>err.log"))
        assertEquals(listOf("./gradlew test < /dev/null"), flagged("./gradlew test < /dev/null"))
        assertEquals(listOf("./gradlew test &>> all.log"), flagged("./gradlew test &>> all.log"))
        assertEquals(listOf("./gradlew test >| out.log 2>&-"), flagged("./gradlew test >| out.log 2>&-"))
    }

    @Test
    fun `redirections aren't build arguments`() {
        listOf(
            "./gradlew tasks --all -q 2>&1 | grep sonar",
            "./gradlew tasks > tasks.txt",
            "./gradlew --stop 2>&1",
            "./gradlew help &> out.txt",
            "./gradlew help 2> err.txt",
            "./gradlew tasks <> io.txt",
            "./gradlew tasks <&0",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
    }

    @Test
    fun `background jobs and redirected commands still separate commands`() {
        assertEquals(listOf("./gradlew test"), flagged("docker image rm alpine >/dev/null 2>&1; ./gradlew test"))
        assertEquals(listOf("./gradlew test"), flagged("sleep 1 & ./gradlew test"))
        assertEquals(listOf("./gradlew test"), flagged("sleep 1&./gradlew test"))
        assertEquals(listOf("./gradlew build"), flagged("cat > \"\$(./gradlew build)\""))
    }

    @Test
    fun `a file descriptor is only a whole word`() {
        assertEquals(listOf("./gradlew a2>x"), flagged("./gradlew a2>x"))
        assertEquals(emptyList(), flagged("./gradlew tasks 12>x"))
        assertEquals(listOf("./gradlew tasks ''>x"), flagged("./gradlew tasks ''>x"))
        assertEquals(listOf("./gradlew tasks \"1\">x"), flagged("./gradlew tasks \"1\">x"))
        assertEquals(listOf("./gradlew tasks '1'>x"), flagged("./gradlew tasks '1'>x"))
        assertEquals(emptyList(), flagged("./gradlew tasks 1>x 2>y"))
    }

    @Test
    fun `long-running Gradle tasks aren't flagged`() {
        listOf(
            "./gradlew :webApp:wasmJsBrowserDevelopmentRun --continuous=false > dev.log 2>&1",
            "./gradlew :desktopApp:hotRun --auto",
            "./gradlew :desktopApp:run",
            "./gradlew bootRun",
            "./gradlew -t :core:test",
            "./gradlew --continuous test",
            "./gradlew -p webApp wasmJsBrowserDevelopmentRun",
            "./gradlew :desktopApp:run --args \"--debug\"",
            "./gradlew --console plain bootRun",
            "./gradlew help --task test",
        ).forEach { assertEquals(emptyList(), flagged(it), it) }
    }

    @Test
    fun `long-running tasks next to a build are flagged`() {
        assertEquals(listOf("./gradlew test :desktopApp:run"), flagged("./gradlew test :desktopApp:run"))
        assertEquals(listOf("./gradlew :app:runTests"), flagged("./gradlew :app:runTests"))
        assertEquals(listOf("./gradlew -q"), flagged("./gradlew -q"))
        assertEquals(listOf("./gradlew -p webApp build"), flagged("./gradlew -p webApp build"))
        assertEquals(listOf("./gradlew -x test build"), flagged("./gradlew -x test build"))
    }

    @Test
    fun `keywords and grouping before a build are left out of the quote`() {
        assertEquals(listOf("./gradlew test"), flagged("{ ./gradlew test; } > log"))
        assertEquals(listOf("./gradlew test"), flagged("if ./gradlew test; then echo ok; fi"))
        assertEquals(listOf("./gradlew test"), flagged("! ./gradlew test"))
        assertEquals(listOf("./gradlew test"), flagged("while ./gradlew test; do :; done"))
        assertEquals(listOf("./gradlew test"), flagged("until ! ./gradlew test; do :; done"))
        assertEquals(listOf("./gradlew test"), flagged("if true; then :; elif ./gradlew test; then :; fi"))
    }

    @Test
    fun `assignments before a build go before the quote`() {
        assertEquals(listOf(UnwrappedBuild(listOf("JAVA_HOME=/opt/jdk"), "./gradlew test")), builds("JAVA_HOME=/opt/jdk ./gradlew test"))
        assertEquals(listOf(UnwrappedBuild(listOf("A=1", "B='x y'"), "time ./gradlew test")), builds("A=1 B='x y' time ./gradlew test"))
        assertEquals(listOf(UnwrappedBuild(listOf("A=1"), "./gradlew test")), builds("if A=1 ./gradlew test; then :; fi"))
        assertEquals(listOf(UnwrappedBuild(emptyList(), "env A=1 ./gradlew test")), builds("env A=1 ./gradlew test"))
        assertEquals(listOf(UnwrappedBuild(listOf("JAVA_HOME=/opt/jdk"), "./gradlew test")), builds("JAVA_HOME=/opt/jdk \\\n  ./gradlew test"))
        assertEquals(listOf(UnwrappedBuild(listOf("A=1"), ">log ./gradlew test")), builds("A=1 >log ./gradlew test"))
    }

    @Test
    fun `redirections before a build stay in the quote`() {
        assertEquals(listOf(">build.log ./gradlew test"), flagged(">build.log ./gradlew test"))
        assertEquals(listOf("2>/dev/null ./gradlew test"), flagged("2>/dev/null ./gradlew test"))
    }

    @Test
    fun `substitutions as redirection targets stay whole`() {
        assertEquals(listOf("./gradlew test 2> >(tee err.log)"), flagged("./gradlew test 2> >(tee err.log)"))
        assertEquals(listOf("./gradlew test > \$(mktemp)"), flagged("./gradlew test > \$(mktemp)"))
        assertEquals(listOf("./gradlew test > `mktemp`"), flagged("./gradlew test > `mktemp`"))
        assertEquals(listOf("./gradlew test >\$(mktemp) 2>&1"), flagged("./gradlew test >\$(mktemp) 2>&1 | tail"))
        assertEquals(emptyList(), flagged("./gradlew tasks > \$(mktemp)"))
        assertEquals(emptyList(), flagged("./gradlew tasks >(tee tasks.log)"))
        assertEquals(emptyList(), flagged("./gradlew tasks <(echo all)"))
    }

    @Test
    fun `builds inside process substitutions are flagged`() {
        assertEquals(listOf("./gradlew -q printSize"), flagged("diff <(./gradlew -q printSize) size.txt"))
        assertEquals(listOf("./gradlew build"), flagged("./gradlew tasks > >(./gradlew build)"))
        assertEquals(listOf("./gradlew build"), flagged("./gradlew tasks > \$(./gradlew build)"))
    }
}
