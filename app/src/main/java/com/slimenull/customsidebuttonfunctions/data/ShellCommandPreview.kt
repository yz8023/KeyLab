package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.AppSettings

/** Display-only. Never executes, modifies, or logs an imported command. */
internal object ShellCommandPreview {
    data class Preview(val total: Int, val text: String, val truncated: Boolean)
    private const val MAX_OUTPUT = 12_000

    fun build(settings: AppSettings): Preview {
        val commands = buildList {
            add("single" to settings.singleCustom.shellCommand)
            add("double" to settings.doubleCustom.shellCommand)
            add("long" to settings.longCustom.shellCommand)
            settings.morseBindings.forEach { add("morse:${it.sequence}" to it.custom.shellCommand) }
            val keys = settings.physicalKeys
            listOf("left" to keys.left, "right" to keys.right, "volume_up" to keys.volumeUp, "volume_down" to keys.volumeDown).forEach { (name, profile) ->
                add("$name:single" to profile.single.custom.shellCommand)
                add("$name:double" to profile.double.custom.shellCommand)
                add("$name:long" to profile.long.custom.shellCommand)
            }
            com.slimenull.customsidebuttonfunctions.model.PhysicalChord.entries.forEach { chord ->
                add("chord:${chord.name.lowercase()}" to keys.chords.binding(chord).custom.shellCommand)
            }
            add("slide_up" to keys.slideUp.binding.custom.shellCommand)
            add("slide_down" to keys.slideDown.binding.custom.shellCommand)
        }.filter { it.second.isNotEmpty() }
        val output = StringBuilder()
        var truncated = false
        outer@ for ((location, command) in commands) {
            val prefix = if (output.isEmpty()) "$location: " else "\n\n$location: "
            if (output.length + prefix.length > MAX_OUTPUT) { truncated = true; break }
            output.append(prefix)
            for (char in command) {
                // Escape control and format characters, including bidirectional overrides,
                // so hidden characters and multiline commands cannot disguise the preview.
                val display = when {
                    char == '\\' -> "\\\\"
                    char == '\n' -> "\\n"
                    char == '\r' -> "\\r"
                    char == '\t' -> "\\t"
                    Character.isISOControl(char) || Character.getType(char) == Character.FORMAT.toInt() ->
                        "\\u" + char.code.toString(16).padStart(4, '0')
                    else -> char.toString()
                }
                if (output.length + display.length > MAX_OUTPUT) { truncated = true; break@outer }
                output.append(display)
            }
        }
        return Preview(commands.size, output.toString(), truncated)
    }
}
