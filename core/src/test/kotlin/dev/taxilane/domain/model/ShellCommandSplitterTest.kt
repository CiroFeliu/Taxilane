package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ShellCommandSplitterTest {

    private fun words(command: String) = ShellCommandSplitter.split(command).map { it.words }

    private fun texts(command: String) = ShellCommandSplitter.split(command).map { it.text }

    @Test
    fun `operators separate commands and keep their text`() {
        assertEquals(
            listOf("cd app", "mvn verify", "tail -5", "echo done", "true"),
            texts("cd app && mvn verify | tail -5; echo done & (true)"),
        )
        assertEquals(listOf(listOf("a"), listOf("b")), words("a\nb"))
        assertEquals(listOf(listOf("echo"), listOf("date")), words("echo \$(date)"))
        assertEquals(listOf(listOf("echo"), listOf("date")), words("echo `date`"))
    }

    @Test
    fun `quotes join words and hide separators`() {
        assertEquals(listOf(listOf("grep", "a|b", "file")), words("grep \"a|b\" file"))
        assertEquals(listOf(listOf("grep", "a;b(c)", "file")), words("grep 'a;b(c)' file"))
        assertEquals(listOf(listOf("echo", "abc")), words("echo a\"b\"'c'"))
        assertEquals(listOf(listOf("echo", "")), words("echo \"\""))
        assertEquals(listOf(listOf("echo", "rest of it")), words("echo 'rest of it"))
        assertEquals(listOf(listOf("echo", "rest; of it")), words("echo \"rest; of it"))
    }

    @Test
    fun `backslashes inside double quotes escape only what the shell escapes`() {
        assertEquals(listOf(listOf("echo", "say \"hi\" \\ \$ `")), words("echo \"say \\\"hi\\\" \\\\ \\\$ \\`\""))
        assertEquals(listOf(listOf("echo", "a\\nb")), words("echo \"a\\nb\""))
        assertEquals(listOf(listOf("echo", "a\\")), words("echo \"a\\"))
    }

    @Test
    fun `backslashes outside quotes`() {
        assertEquals(listOf(listOf("echo", "a;b", "c d")), words("echo a\\;b c\\ d"))
        assertEquals(listOf(listOf("echo", "ab")), words("echo a\\\nb"))
        assertEquals(listOf(listOf("C:\\tools\\mvn.cmd", "package")), words("C:\\tools\\mvn.cmd package"))
        assertEquals(listOf(listOf("echo")), words("echo \\"))
    }

    @Test
    fun `heredoc bodies are skipped`() {
        assertEquals(listOf(listOf("cat"), listOf("next")), words("cat <<EOF\nbody; ./gradlew test\nEOF\nnext"))
        assertEquals(listOf(listOf("cat"), listOf("next")), words("cat << 'EOF'\nbody\nEOF\nnext"))
        assertEquals(listOf(listOf("cat"), listOf("next")), words("cat <<-END\n\tbody\n\tEND\nnext"))
        assertEquals(listOf(listOf("cat", "x"), listOf("next")), words("cat <<A x <<B\none\nA\ntwo\nB\nnext"))
        assertEquals(listOf(listOf("cat"), listOf("grep", "x")), words("cat <<EOF | grep x\nbody\nEOF"))
        assertEquals(listOf(listOf("cat")), words("cat <<EOF\nnever closed"))
        assertEquals(listOf(listOf("cat")), words("cat <<EOF"))
        assertEquals(listOf(listOf("cat")), words("cat <<"))
        assertEquals(listOf(listOf("cat"), listOf("x")), words("cat <<;x"))
    }

    @Test
    fun `substitutions inside double quotes are commands`() {
        assertEquals(listOf(listOf("date"), listOf("echo", "today  ok")), words("echo \"today `date` ok\""))
        assertEquals(listOf(listOf("date"), listOf("echo", "today  ok")), words("echo \"today \$(date) ok\""))
        assertEquals(listOf(listOf("a"), listOf("b"), listOf("echo", "x")), words("echo \"x\$(a (b))\""))
        assertEquals(listOf(listOf("cat"), listOf("gh", "--body", "")), words("gh --body \"\$(cat <<'EOF'\nRun (./mvnw verify\nEOF\n)\""))
        assertEquals(listOf(listOf("date"), listOf("echo", "")), words("echo \"\$(date"))
        assertEquals(listOf(listOf("echo", "\$((2*3))")), words("echo \"\$((2*3))\""))
    }

    @Test
    fun `comments and arithmetic are text`() {
        assertEquals(listOf(listOf("next")), words("# it's a note; ./gradlew test\nnext"))
        assertEquals(listOf(listOf("echo", "a#b")), words("echo a#b # trailing"))
        assertEquals(listOf(listOf("echo", "\$((1<<4))"), listOf("next")), words("echo \$((1<<4))\nnext"))
        assertEquals(listOf(listOf("((x<<2))"), listOf("next")), words("((x<<2))\nnext"))
        assertEquals(listOf(listOf("echo", "\$((1<<4")), words("echo \$((1<<4"))
    }

    @Test
    fun `heredocs end at a delimiter followed by a carriage return`() {
        assertEquals(listOf(listOf("cat"), listOf("next")), words("cat <<EOF\r\nbody\r\nEOF\r\nnext"))
    }

    @Test
    fun `here-strings aren't heredocs`() {
        assertEquals(listOf(listOf("cat", "<<<", "word"), listOf("next")), words("cat <<< word\nnext"))
    }

    @Test
    fun `empty commands are dropped`() {
        assertEquals(emptyList(), words(""))
        assertEquals(emptyList(), words(" ;; && \n"))
    }

    @Test
    fun `process substitutions are words that keep their commands`() {
        assertEquals(listOf(listOf("tee", "err.log"), listOf("diff", "<(tee err.log)", "b")), words("diff <(tee err.log) b"))
        assertEquals(listOf("sort", "cat a >(sort) b"), texts("cat a >(sort) b"))
        assertEquals(listOf("ls", "cat <(ls"), texts("cat <(ls"))
    }

    @Test
    fun `substitutions as redirection targets stay in the segment`() {
        assertEquals(listOf("tee err.log", "make 2> >(tee err.log)"), texts("make 2> >(tee err.log)"))
        assertEquals(listOf("mktemp", "make > \$(mktemp) 2>&1"), texts("make > \$(mktemp) 2>&1"))
        assertEquals(listOf(listOf("mktemp"), listOf("make", "all")), words("make > `mktemp` all"))
        assertEquals(listOf("make > \$((1 + 2)).log all"), texts("make > \$((1 + 2)).log all"))
    }

    @Test
    fun `segments know where each word is`() {
        assertEquals(listOf(0..6, 8..11, 14..17), ShellCommandSplitter.split("  A='x y' make  test > out ").single().wordSpans)
        assertEquals(listOf(0..2, 4..8), ShellCommandSplitter.split("cat <(ls)").last().wordSpans)
    }
}
