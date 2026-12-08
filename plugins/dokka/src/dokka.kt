// SPDX-License-Identifier: GPL-3.0-or-later
package org.meshtastic.toolchain.dokka

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

private fun String.json() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun dokkaHtml(
    moduleName: String,
    moduleDirPath: String,
    @Input cliClasspath: Classpath,
    @Input pluginsClasspath: Classpath,
    outDirPath: String,
    @Output configDir: Path,
) {
    // Dokka leaves pages of removed declarations behind, so each run starts from an empty directory.
    val out = Path.of(outDirPath).also { it.toFile().deleteRecursively() }.createDirectories()
    val src = Path.of(moduleDirPath, "src")
    val config = configDir.createDirectories().resolve("dokka.json")
    config.writeText(
        """
        {
          "moduleName": ${moduleName.json()},
          "outputDir": ${out.toString().json()},
          "pluginsClasspath": [${pluginsClasspath.resolvedFiles.joinToString { it.toString().json() }}],
          "sourceSets": [{
            "sourceSetID": {"scopeId": ${moduleName.json()}, "sourceSetName": "common"},
            "displayName": "common",
            "analysisPlatform": "common",
            "sourceRoots": [${src.toString().json()}]
          }]
        }
        """.trimIndent(),
    )
    val command = listOf(
        ProcessHandle.current().info().command().orElse("java"),
        "-cp",
        cliClasspath.resolvedFiles.joinToString(File.pathSeparator),
        "org.jetbrains.dokka.MainKt",
        config.toString(),
    )
    check(ProcessBuilder(command).inheritIO().start().waitFor() == 0) { "Dokka failed" }
    println("Dokka HTML: $out")
}
