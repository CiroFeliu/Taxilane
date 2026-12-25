package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class RedactorSpacedPathsTest {

    private val redactor = Redactor(home = "/Users/jane", userName = "jane", projectNames = { emptyList() }, branchNames = { emptyList() }, folders = { emptyList() })

    private fun assertRedacted(vararg messages: Pair<String, String>) =
        messages.forEach { (message, expected) -> assertEquals(expected, redactor.redact(message), message) }

    @Test
    fun `folders with spaces are hidden with the rest of their path`() = assertRedacted(
        "Couldn't read /Volumes/Acme Work/main-repo/.taxilane.json while loading" to "Couldn't read <path> while loading",
        "Couldn't read /home/jane/Acme  Big Work/repo/a.txt" to "Couldn't read <path>",
        "Couldn't read ~/Acme Work/a.txt because Git tracks it" to "Couldn't read <path> because Git tracks it",
        "/Volumes/Acme, Inc (old)/a.txt is locked" to "<path> is locked",
        "/Volumes/Work that is Acme/a.txt is locked" to "<path> is locked",
    )

    @Test
    fun `the last folder is hidden up to a word of the sentence`() = assertRedacted(
        "/Users/jane/Acme Work isn't a Git repository" to "<path> isn't a Git repository",
        "/Users/jane/Acme Work isn’t a Git repository" to "<path> isn’t a Git repository",
        "/Users/jane/Acme Work, which is new" to "<path>, which is new",
        "fatal: /Users/jane/Acme Work: No such file or directory" to "fatal: <path>: No such file or directory",
        "java.io.FileNotFoundException: /Users/jane/Acme Work (No such file or directory)" to
            "java.io.FileNotFoundException: <path> (No such file or directory)",
        "/: denied" to "<path>: denied",
        "Couldn't read /Users/jane/Acme Work." to "Couldn't read <path>.",
    )

    @Test
    fun `the reason after a path without spaces is kept`() = assertRedacted(
        "The folder /x/repo no longer has a file" to "The folder <path> no longer has a file",
        "/x/repo not found" to "<path> not found",
        "on macOS, /usr/bin/java only works once a JDK is installed" to "on macOS, <path> only works once a JDK is installed",
    )

    @Test
    fun `paths after a colon or in a line that starts with at are hidden`() = assertRedacted(
        "error in PATH:/Volumes/Acme Work/a" to "error in PATH:<path>",
        "file:/Volumes/Acme Work/a is locked" to "file:<path> is locked",
        "file:///Volumes/Acme Work/a is locked" to "file:<path> is locked",
        "at /Volumes/Acme Work/a" to "at <path>",
        "at C:\\Acme Work\\a (x)" to "at <path>)",
        "  at java.base/java.lang.Thread.run(Thread.java:1)" to "  at java.base/java.lang.Thread.run(Thread.java:1)",
    )

    @Test
    fun `words that could be part of the last folder are hidden`() = assertRedacted(
        "Opened /Users/jane/Notes for Acme" to "Opened <path>",
        "Opened /Users/jane/Acme (old client)" to "Opened <path>)",
        "Opened /Users/jane/Work - Acme" to "Opened <path>",
    )

    @Test
    fun `Windows paths and network shares are hidden whole`() = assertRedacted(
        "Couldn't read C:\\Users\\Jane Doe\\Acme Work\\main-repo" to "Couldn't read <path>",
        "Couldn't read D:/Acme Work/main repo while loading" to "Couldn't read <path> while loading",
        "Couldn't read \\\\server\\Acme Work\\main-repo while loading" to "Couldn't read <path> while loading",
        "\\\\?\\C:\\Acme Work\\a.txt is locked" to "<path> is locked",
        "C:\\Acme Work\\a.txt: Access is denied" to "<path>: Access is denied",
        "C:\\Acme Work\\a.txt (Access is denied)" to "<path> (Access is denied)",
    )

    @Test
    fun `each path of a message is hidden on its own`() = assertRedacted(
        "Couldn't copy /Volumes/Acme Work/a.txt to /Volumes/Other Work/b.txt" to "Couldn't copy <path> to <path>",
        "Couldn't copy C:\\Acme Work to D:\\Other Work" to "Couldn't copy <path> to <path>",
        "looked in /Volumes/Acme Work, ~/Other Work" to "looked in <path>, <path>",
        "/Volumes/Acme Work, see https://example.com/a b" to "<path> https://example.com/a b",
    )

    @Test
    fun `a quoted path ends at its closing quote`() = assertRedacted(
        "fatal: '/Users/jane/This is Acme' is already checked out" to "fatal: '<path>' is already checked out",
        "fatal: '/x/This is Acme' is already used by worktree at '/y/Acme: new'" to "fatal: '<path>' is already used by worktree at '<path>'",
        "Cannot run program \"/x/Acme Work/java\" (in directory \"/y/Acme Work\"): error=2" to
            "Cannot run program \"<path>\" (in directory \"<path>\"): error=2",
        "'/x/Parents' House/a.txt': can't read 'b'" to "'<path>': can't read 'b'",
        "'/x/Parents' House' is locked" to "'<path>' is locked",
        "'/x/Jane's Work' is locked" to "'<path>' is locked",
        "fatal: '/x/a' is already used by branch 'feature/foo' and others" to "fatal: '<path>' is already used by branch 'feature/foo' and others",
        "'/x/repos' is used by 'main'" to "'<path>' is used by 'main'",
        "'/x/repos' is locked" to "'<path>' is locked",
        "'/x/Acme Work is locked" to "'<path> is locked",
        "'/x/Acme Work '/y/b'" to "'<path> '<path>'",
    )

    @Test
    fun `a path in brackets ends with them`() = assertRedacted(
        "Git 2.45 (/x/Acme Work/git) found" to "Git 2.45 (<path>) found",
        "Multirepo (/x/Acme (old)/a b) found" to "Multirepo (<path>) found",
        "failed (looked in /x/Acme Work) twice" to "failed (looked in <path>) twice",
        "failed (twice) in /x/Acme) Work" to "failed (twice) in <path>",
    )

    @Test
    fun `slashes that don't start a path are kept`() = assertRedacted(
        "3 / 4 done" to "3 / 4 done",
        "about ~5 seconds" to "about ~5 seconds",
    )

    @Test
    fun `known folders are hidden exactly, whatever words they hold`() {
        val redactor = Redactor("C:\\Users\\Jane is Doe", "jane", { emptyList() }, { listOf("path") }, { listOf("/x/This is Acme", "/x/This is Acme/", "/x/Work", "/") })

        listOf(
            "/x/This is Acme isn't a repository" to "<path> isn't a repository",
            "/x/This is Acme/sub is Work/a.txt is locked" to "<path> is locked",
            "'/x/This is Acme' path" to "'<path>' <branch>",
            "Add /x/Work to your list" to "Add <path>",
            "/x/Work Stuff isn't a repository" to "<path> isn't a repository",
            "/x/Work is Acme/sub/a.txt is locked" to "<path> is locked",
            "fatal: '/x/Work Stuff' is not a working tree" to "fatal: '<path>' is not a working tree",
            "C:/users/Jane is Doe isn't a repository" to "<path> isn't a repository",
            "/x/Work.old is Acme/a" to "<path>",
            "/x/Worké/a is locked" to "<path> is locked",
            "C:\\Users\\Jane is Doe" to "<path>",
        ).forEach { (message, expected) -> assertEquals(expected, redactor.redact(message), message) }
        assertEquals("Add <path> to bin/java", redactor.redact("Add /x/a is b to bin/java", listOf("/x/a is b")))
        assertEquals("<path> is locked", redactor.redact("/x/a is b/c d is locked", listOf("/x/a is b")))
        assertEquals("<path> to <path>", redactor.redact("/y/a is b to /y/c", listOf("/y/a is b")))
    }

    @Test
    fun `no folder name survives on any system`() {
        val roots = listOf("/Volumes/Acme Big", "/home/jane/Acme Big", "~/Acme Big", "C:\\Users\\Acme Big", "D:/Acme Big", "\\\\server\\Acme Big")
        val messages = listOf("%s", "Couldn't read %s", "'%s' is locked", "%s: gone", "%s isn't there", "(%s)", "a=%s", "%s, %s", "\"%s\" and %s", "%s Big")
        for (root in roots) for (tail in listOf("", "/Acme", "/Acme Big", "\\Acme Big.txt")) for (message in messages) {
            val redacted = redactor.redact(message.replace("%s", root + tail))
            assertFalse("Acme" in redacted || "Big" in redacted, "$message with $root$tail: $redacted")
        }
    }
}
