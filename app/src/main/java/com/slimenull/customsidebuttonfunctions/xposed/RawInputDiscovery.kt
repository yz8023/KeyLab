package com.slimenull.customsidebuttonfunctions.xposed

import java.io.File

/** Resolves only uniquely named kernel input sources; event numbers are never fixed. */
internal object RawInputDiscovery {
    data class Result(val event: String?, val detail: String)

    fun resolve(
        name: String,
        sysfs: File = File("/sys/class/input"),
        proc: File = File("/proc/bus/input/devices")
    ): Result {
        val observations = mutableListOf<String>()
        val enumeration = runCatching { sysfs.listFiles() }
        val entries = enumeration.getOrNull()
        val matches = entries?.filter { entry ->
            if (!entry.name.matches(Regex("event[0-9]+"))) return@filter false
            runCatching { File(entry, "device/name").readText().trim() }.fold(
                onSuccess = { observed -> observations.add("${entry.name}=$observed"); observed == name },
                onFailure = { error ->
                    observations.add("${entry.name}=${error.javaClass.simpleName}:${error.message}")
                    false
                }
            )
        }.orEmpty()
        if (matches.size == 1) return Result(matches.single().name, "sysfs")
        if (matches.size > 1) return Result(null, "ambiguous sysfs source=$name")
        val registry = runCatching { proc.readText() }
        val event = registry.getOrNull()?.let { fromRegistry(it, name) }
        return Result(event, "sysfs entries=${entries?.size ?: "unavailable"} error=${enumeration.exceptionOrNull()} " +
            "observations=${observations.joinToString("; ")} proc=" +
            (registry.exceptionOrNull()?.let { "${it.javaClass.simpleName}:${it.message}" }
                ?: event ?: "missing or ambiguous"))
    }

    internal fun fromRegistry(text: String, name: String): String? {
        val records = text.split(Regex("\\r?\\n[ \\t]*\\r?\\n"))
        val matches = records.filter { record ->
            record.lineSequence().any { it.trim() == "N: Name=\"$name\"" }
        }
        if (matches.size != 1) return null
        val handlers = matches.single().lineSequence().filter { it.startsWith("H: Handlers=") }.toList()
        if (handlers.size != 1) return null
        return handlers.single().substringAfter('=').trim().split(Regex("\\s+"))
            .filter { it.matches(Regex("event[0-9]+")) }.singleOrNull()
    }
}
