package com.foleyit.itflow.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The release build renames fields of any class the shrinker rules do not keep, and Gson then
 * reads nothing into it, or crashes. The rules keep data.api and data.local; this keeps every
 * class Gson reads inside them.
 */
class StoredAndReadClassesTest {
    private val main = File("src/main/java/com/foleyit/itflow")
    private val sources = main.walkTopDown().filter { it.extension == "kt" }.toList()

    @Test
    fun everyClassReadByGsonIsKeptByTheShrinker() {
        assertTrue("run from the app module", sources.isNotEmpty())
        val read = sources.flatMap { file ->
            Regex("""fromJson\([^\n]*?(\w+)::class\.java""").findAll(file.readText()).map { it.groupValues[1] }.toList()
        }.toSet() - "Map"
        val kept = sources.filter { it.parentFile?.path?.replace('\\', '/')?.let { p -> p.endsWith("data/api") || p.endsWith("data/local") } == true }
            .joinToString("\n") { it.readText() }
        assertEquals(emptyList<String>(), read.filterNot { Regex("""class $it\b""").containsMatchIn(kept) })
        val rules = File("proguard-rules.pro").readText()
        assertTrue(rules.contains("-keep class com.foleyit.itflow.data.api.**"))
        assertTrue(rules.contains("-keep class com.foleyit.itflow.data.local.**"))
    }
}
