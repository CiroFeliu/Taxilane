package dev.taxilane.cli

import dev.taxilane.infrastructure.TaxilaneFiles
import java.nio.file.Files
import java.nio.file.Path

const val FICTIONAL_HOME = "/home/dev"

private val isolatedHomes: Path by lazy {
    Files.createTempDirectory("taxilane-cli-test").also { root ->
        Runtime.getRuntime().addShutdownHook(Thread { root.toFile().deleteRecursively() })
    }
}

fun isolatedTaxilaneFiles(home: String): TaxilaneFiles =
    TaxilaneFiles(if (home == FICTIONAL_HOME) Files.createTempDirectory(isolatedHomes, "home").toString() else home)
