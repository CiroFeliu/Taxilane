package dev.taxilane.domain.usecase

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonTextPatchTest {

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun patch(original: String?, updated: String): String = JsonTextPatch.write(original, json(updated))

    @Test
    fun `a missing or blank file is written with two spaces and a final newline`() {
        assertEquals("{\n  \"a\": [\n    1\n  ]\n}\n", patch(null, """{"a":[1]}"""))
        assertEquals("{\n  \"a\": 1\n}\n", patch("  ", """{"a":1}"""))
    }

    @Test
    fun `a one-line file stays on one line`() {
        assertEquals("""{"a": 1,"hooks":{"Stop":[2]},"b":{"c":true}}""", patch("""{"a": 1,"hooks":{"Stop":[1]}}""", """{"a":1,"hooks":{"Stop":[2]},"b":{"c":true}}"""))
        assertEquals("""{"h":{"x":1}}""", patch("""{"h":{}}""", """{"h":{"x":1}}"""))
    }

    @Test
    fun `members are added to an empty object with the default indentation`() {
        assertEquals("{\n  \"b\": 2\n}", patch("{}", """{"b":2}"""))
        assertEquals("{}", patch("{}", "{}"))
    }

    @Test
    fun `removing every member empties the object and replacing them all writes the new ones`() {
        assertEquals("{\"keep\":{}}", patch("""{"keep":{"a":1,"b":2}}""", """{"keep":{}}"""))
        assertEquals("{\n    \"b\": 2\n}", patch("{\n    \"a\": 1\n}", """{"b":2}"""))
    }

    @Test
    fun `members are removed with their separators wherever they are`() {
        val original = "{\n  \"a\": 1,\n  \"b\": 2,\n  \"c\": 3,\n  \"d\": 4\n}"

        assertEquals("{\n  \"c\": 3\n}", patch(original, """{"c":3}"""))
        assertEquals("{\n  \"b\": 2,\n  \"e\": 5\n}", patch(original, """{"b":2,"e":5}"""))
    }

    @Test
    fun `nested objects are patched member by member and other values are replaced`() {
        val original = "{\n\t\"outer\": {\n\t\t\"keep\" : \"x\\\"y\",\n\t\t\"inner\": [1, 2]\n\t},\n\t\"flag\": {\"on\": true}\n}\n"

        assertEquals(
            "{\n\t\"outer\": {\n\t\t\"keep\" : \"x\\\"y\",\n\t\t\"inner\": [\n\t\t\t3\n\t\t]\n\t},\n\t\"flag\": false\n}\n",
            patch(original, """{"outer":{"keep":"x\"y","inner":[3]},"flag":false}"""),
        )
    }

    @Test
    fun `containers with strings and nesting are skipped whole`() {
        val original = """{"a":[{"s":"]}"},[2]],"b":1}"""

        assertEquals("""{"a":[{"s":"]}"},[2]],"b":2}""", patch(original, """{"a":[{"s":"]}"},[2]],"b":2}"""))
    }

    @Test
    fun `text that can't be scanned is rendered whole, keeping its final newline`() {
        assertEquals("{\n  \"a\": 1\n}\n", patch("not json\n", """{"a":1}"""))
        assertEquals("{\n  \"a\": 1\n}", patch("[1]", """{"a":1}"""))
    }

    @Test
    fun `a file with Windows line endings keeps them in the lines it writes`() {
        val original = "{\r\n  \"a\": 1\r\n}\r\n"

        assertEquals("{\r\n  \"a\": 1,\r\n  \"b\": [\r\n    2\r\n  ]\r\n}\r\n", patch(original, """{"a":1,"b":[2]}"""))
    }

    @Test
    fun `the indentation comes from the indented lines even when the first key shares the brace's line`() {
        val original = "{ \"a\": 1,\n    \"b\": {\n        \"c\": 2\n    }\n}"

        assertEquals("{ \"a\": 1,\n    \"b\": {\n        \"c\": 3\n    }\n}", patch(original, """{"a":1,"b":{"c":3}}"""))
        assertEquals("{ \"a\": 2,\n    \"b\": {\n        \"c\": 2\n    },\n    \"d\": [\n        1\n    ]\n}", patch(original, """{"a":2,"b":{"c":2},"d":[1]}"""))
    }

    @Test
    fun `a multi-line file without indentation gets the default one`() {
        assertEquals("{\n\"a\": 1,\n  \"b\": 2\n}", patch("{\n\"a\": 1\n}", """{"a":1,"b":2}"""))
    }
}
