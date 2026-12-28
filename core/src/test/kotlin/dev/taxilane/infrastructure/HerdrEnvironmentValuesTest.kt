package dev.taxilane.infrastructure

import kotlin.test.Test
import kotlin.test.assertEquals

class HerdrEnvironmentValuesTest {

    private fun valuesOf(vararg environment: String) =
        HerdrEnvironmentValues(listOf("herdr", "pane", "split", "w1:p1", "--cwd", "/w") + environment.flatMap { listOf("--env", it) } + "--focus")

    @Test
    fun `the shown command keeps the names and hides the values`() {
        val values = valuesOf("API_TOKEN=made-up-token-value-1234", "EMPTY=", "PAIR=made-up=with-equals", "BARE")

        assertEquals(
            listOf(
                "herdr", "pane", "split", "w1:p1", "--cwd", "/w",
                "--env", "API_TOKEN=<hidden>", "--env", "EMPTY=<hidden>", "--env", "PAIR=<hidden>", "--env", "BARE",
                "--focus",
            ),
            values.shownCommand,
        )
    }

    @Test
    fun `a command without environment is shown as it is`() {
        val values = HerdrEnvironmentValues(listOf("--env"))

        assertEquals(listOf("--env"), values.shownCommand)
        assertEquals("exit code 2 for A=b", values.hide("exit code 2 for A=b"))
        assertEquals(listOf("herdr", "pane", "close", "w1:p1"), HerdrEnvironmentValues(listOf("herdr", "pane", "close", "w1:p1")).shownCommand)
    }

    @Test
    fun `every value is removed from a text, with or without its name`() {
        val values = valuesOf("API_TOKEN=made-up-token-value-1234", "DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app")

        assertEquals(
            "invalid --env API_TOKEN=<hidden>: '<hidden>' and <hidden>",
            values.hide("invalid --env API_TOKEN=made-up-token-value-1234: 'made-up-token-value-1234' and postgres://app:made-up-password@db.example.test:5432/app"),
        )
    }

    @Test
    fun `a value that contains another is hidden whole and special characters are taken literally`() {
        val values = valuesOf("SHORT=made-up", "LONG=made-up-longer", "PATTERN=(made.up)+[x]", "INSIDE=hid", "EMPTY=", "BARE")

        assertEquals("<hidden> <hidden> <hidden> made_up", values.hide("made-up-longer made-up (made.up)+[x] made_up"))
        assertEquals("<hidden>", values.hide("made-up"))
        assertEquals("", values.hide(""))
    }

    @Test
    fun `values that overlap or touch in a text are hidden together`() {
        val values = valuesOf("PREFIX=task-", "ID=-9made-up", "NEXT=following")

        assertEquals("no pane for <hidden>", values.hide("no pane for task-9made-up"))
        assertEquals("<hidden> and <hidden>", values.hide("task-following and -9made-upfollowingtask-"))
    }

    @Test
    fun `a value repeated escaped or without its surrounding spaces is hidden too`() {
        val values = valuesOf("WINDOWS=C:\\made-up\\folder", "JSON={\"key\":\"made-up-json-value\"}", "PADDED= made-up-padded \n")

        assertEquals("invalid env \"WINDOWS=<hidden>\"", values.hide("invalid env \"WINDOWS=C:\\\\made-up\\\\folder\""))
        assertEquals("invalid env <hidden>", values.hide("invalid env {\\\"key\\\":\\\"made-up-json-value\\\"}"))
        assertEquals(
            "invalid env \"CONTROL=<hidden>\"",
            valuesOf("CONTROL=made-up\u001b[0m\t\r\n\"quoted\"\\end").hide("invalid env \"CONTROL=made-up\\u{1b}[0m\\t\\r\\n\\\"quoted\\\"\\\\end\""),
        )
        assertEquals("unknown argument: PADDED=<hidden>", values.hide("unknown argument: PADDED=made-up-padded"))
        assertEquals("unknown argument: PADDED=<hidden>", values.hide("unknown argument: PADDED= made-up-padded \\n"))
    }

    @Test
    fun `an option's value that reads like the environment option isn't taken for it`() {
        val command = listOf("herdr", "workspace", "create", "--cwd", "/w", "--label", "--env", "--focus")

        assertEquals(command, HerdrEnvironmentValues(command).shownCommand)
        assertEquals(
            listOf("herdr", "--label", "--env", "--env", "A=<hidden>", "--no-focus"),
            HerdrEnvironmentValues(listOf("herdr", "--label", "--env", "--env", "A=made-up", "--no-focus")).shownCommand,
        )
    }

    @Test
    fun `a path that holds or follows a value is hidden whole`() {
        val text = "Couldn't read /srv/private/customer/config"

        assertEquals("Couldn't read <hidden>", valuesOf("BASE_PATH=/").hide(text))
        assertEquals("Couldn't read <hidden>", valuesOf("BASE_PATH=/srv").hide(text))
        assertEquals("Couldn't read <hidden>", valuesOf("LETTER=v").hide(text))
        assertEquals("Couldn't <hidden>", valuesOf("WORD=read ").hide(text))
        assertEquals("Couldn't<hidden>read<hidden>", valuesOf("SPACE= ").hide(text))
        assertEquals("cwd<hidden>", valuesOf("SIGN==").hide("cwd=/srv/private"))
        assertEquals("no <hidden>: denied", valuesOf("QUOTE='").hide("no '/srv/my folder/config': denied"))
        assertEquals("no <hidden>: denied", valuesOf("BASE_PATH=/srv").hide("no /srv/my folder/config: denied"))
        assertEquals("Couldn't read <hidden>", valuesOf("PREFIX=Team:").hide("Couldn't read /srv/Team: Acme/config"))
        assertEquals("Couldn't open <hidden>:<hidden>", valuesOf("PART=le").hide("Couldn't open file:///srv/private/customer/config"))
        assertEquals("no <hidden>: denied", valuesOf("DRIVE=C").hide("no C:\\Users\\dev\\made-up: denied"))
        assertEquals("first <hidden>\nthen <hidden> and /srv/kept", valuesOf("NAME=private").hide("first /srv/private\nthen /opt/private/x and /srv/kept"))
    }

    @Test
    fun `a name that holds a value is hidden whole`() {
        assertEquals("no workspace for <hidden> on <hidden>", valuesOf("DASH=-").hide("no workspace for main-repo on feature/TASK-9"))
        assertEquals(
            "Couldn't read <hidden>: no workspace for <hidden>",
            valuesOf("BASE_PATH=/", "DASH=-").hide("Couldn't read /srv/private/config: no workspace for main-repo"),
        )
        assertEquals("no workspace for <hidden>: <hidden>", valuesOf("ID=TASK").hide("no workspace for feature/TASK-9: TASK."))
        assertEquals("no workspace for <hidden>", valuesOf("PART=web").hide("no workspace for disen\u0303o-web"))
        assertEquals("invalid NAME=<hidden> in '<hidden>:<hidden>'", valuesOf("NAME=1").hide("invalid NAME=1 in 'w1:p1'"))
    }
}
