// SPDX-License-Identifier: GPL-3.0-or-later
package org.meshtastic.toolchain.lint

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.io.File
import java.nio.file.Path
import java.time.Year
import kotlin.io.path.createParentDirectories
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import kotlin.io.path.writeText

// ktlint over every Kotlin source file, reading the repo's .editorconfig, and a check that each file opens with the license
// header.
@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun lint(
    @Input settings: Settings,
    moduleDirPath: String,
    @Input ktlintClasspath: Classpath,
    format: Boolean,
    @Output report: Path,
) {
    val moduleDir = Path.of(moduleDirPath)
    val files = moduleDir.listDirectoryEntries()
        .filter { it.isDirectory() && (it.name.startsWith("src") || it.name.startsWith("test")) }
        .flatMap { dir -> dir.walk().filter { it.isRegularFile() && it.name.endsWith(".kt") }.toList() }
        .filter { it.name !in settings.excludes }
        .sorted()
    report.createParentDirectories()
    if (files.isEmpty()) {
        report.writeText("")
        return
    }

    val headerProblems = settings.licenseHeader?.let { checkHeaders(it, files, moduleDir, format) }.orEmpty()

    val command = buildList {
        add(ProcessHandle.current().info().command().orElse("java"))
        add("-cp")
        add(ktlintClasspath.resolvedFiles.joinToString(File.pathSeparator))
        add("com.pinterest.ktlint.Main")
        add("--relative")
        if (format) add("--format")
        files.forEach { add(it.relativeTo(moduleDir).toString()) }
    }
    val process = ProcessBuilder(command).directory(moduleDir.toFile()).redirectErrorStream(true).start()
    // ktlint's embedded compiler warns about sun.misc.Unsafe on newer JREs; that says nothing about the code.
    val output = process.inputStream.bufferedReader().readLines()
        .filterNot { it.startsWith("WARNING: ") && ("Unsafe" in it || "terminally deprecated" in it) }
        .joinToString("") { "$it\n" }
    val exit = process.waitFor()
    report.writeText(output + headerProblems.joinToString("\n"))
    if (output.isNotBlank()) print(output)
    headerProblems.forEach(::println)
    check(exit == 0 && headerProblems.isEmpty()) {
        "lint found problems in ${moduleDir.name}" + if (format) "" else ": run `./kotlin do format` to fix what can be fixed"
    }
}

private fun checkHeaders(headerFile: Path, files: List<Path>, moduleDir: Path, format: Boolean): List<String> {
    val template = headerFile.readText().trimEnd()
    val pattern = Regex(
        template.split("\$YEAR").joinToString("""\d{4}(?:-\d{4})?""") { Regex.escape(it) },
    ).toPattern()
    val stamped = template.replace("\$YEAR", Year.now().toString())
    return files.mapNotNull { file ->
        val text = file.readText()
        when {
            pattern.matcher(text).lookingAt() -> null
            format -> {
                file.writeText(stamped + "\n\n" + text.trimStart())
                null
            }
            else -> "${file.relativeTo(moduleDir)}: does not open with the license header"
        }
    }
}
