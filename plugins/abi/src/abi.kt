// SPDX-License-Identifier: GPL-3.0-or-later
package org.meshtastic.toolchain.abi

import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import org.jetbrains.kotlin.abi.tools.AbiFilters
import org.jetbrains.kotlin.abi.tools.AbiTools
import org.jetbrains.kotlin.abi.tools.KlibTarget
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.useLines
import kotlin.io.path.writeText

private val tools: AbiTools by lazy { AbiTools.getInstance(AbiTools::class.java.classLoader) }

private const val TARGETS_PREFIX = "// Targets: ["

/** The targets a committed klib dump covers, from its `// Targets: [a, b]` header; empty when there is no dump. */
internal fun baselineTargets(klibDump: Path): Set<String> {
    if (!klibDump.exists()) return emptySet()
    val header = klibDump.useLines { lines -> lines.firstOrNull { it.startsWith(TARGETS_PREFIX) } } ?: return emptySet()
    return header.removePrefix(TARGETS_PREFIX).substringBefore(']').split(',').map { it.trim() }.filter { it.isNotEmpty() }
        .toSet()
}

private fun names(module: String) = listOf("$module.api", "$module.klib.api")

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun dumpAbi(
    @Input(inferTaskDependency = false) buildTasksDir: Path,
    moduleName: String,
    @Input(inferTaskDependency = false) baselineDir: Path,
    @Output outDir: Path,
) {
    val jar = buildTasksDir.resolve("_${moduleName}_jarJvm/$moduleName-jvm.jar")
    check(jar.exists()) { "no JVM jar at $jar: run `./kotlin build` first" }
    val jvmText = StringBuilder().also { tools.printJvmDump(it, listOf(jar.toFile()), AbiFilters.EMPTY) }.toString()

    val prefix = "_${moduleName}_compile"
    val klibs = buildTasksDir.listDirectoryEntries()
        .filter { it.isDirectory() && it.name.startsWith(prefix) && "Test" !in it.name && !it.name.endsWith("Release") }
        .mapNotNull { dir ->
            dir.resolve("$moduleName.klib").takeIf { it.exists() }
                ?.let { dir.name.removePrefix(prefix).removeSuffix("Debug").replaceFirstChar(Char::lowercase) to it }
        }
        .filter { (name, _) -> name != "jvm" && name != "android" && !name.startsWith("metadata") }
        .sortedBy { it.first }
    val merged = tools.createKlibDump()
    klibs.forEach { (name, klib) -> merged.merge(tools.extractKlibAbi(klib.toFile(), KlibTarget(name))) }

    // The Toolchain builds Apple targets only on a Mac and skips them silently elsewhere, so a build that lacks a
    // target the baseline has would dump or diff as if that target's API were removed.
    val klibName = names(moduleName)[1]
    val missing = baselineTargets(baselineDir.resolve(klibName)) - klibs.map { it.first }.toSet()
    check(missing.isEmpty()) {
        "the build has no klib for ${missing.sorted().joinToString()}, which $klibName covers. Run `./kotlin build` on " +
            "macOS first; to drop a target on purpose, delete $klibName and run `./kotlin do updateAbi`."
    }
    outDir.createDirectories()
    outDir.resolve(names(moduleName)[0]).writeText(jvmText)
    outDir.resolve(klibName).writeText(merged.print(StringBuilder()).toString())
    println("dumped the ABI of $moduleName (${klibs.size} klib targets)")
}

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun checkAbi(@Input builtDir: Path, @Input(inferTaskDependency = false) baselineDir: Path, moduleName: String) {
    val diffs = names(moduleName).mapNotNull { name ->
        val baseline = baselineDir.resolve(name)
        if (!baseline.exists()) "$name is not committed" else tools.filesDiff(baseline.toFile(), builtDir.resolve(name).toFile())
    }
    check(diffs.isEmpty()) { diffs.joinToString("\n") + "\nrun `./kotlin do updateAbi` if the change is intended" }
    println("ABI check passed for $moduleName")
}

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun updateAbi(@Input builtDir: Path, @Output baselineDir: Path, moduleName: String) {
    baselineDir.createDirectories()
    names(moduleName).forEach { builtDir.resolve(it).copyTo(baselineDir.resolve(it), overwrite = true) }
    println("wrote ${names(moduleName).joinToString { "api/$it" }}")
}
