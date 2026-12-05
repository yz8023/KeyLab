package com.slimenull.customsidebuttonfunctions.data

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.MorseBinding
import com.slimenull.customsidebuttonfunctions.model.ActionType
import org.junit.Assert.*
import org.junit.Test

class ShellCommandPreviewTest {
    @Test fun listsAllStoredCommandsIncludingInactive() {
        val settings = AppSettings(singleCustom = CustomActionSettings(shellCommand = "first"),
            doubleCustom = CustomActionSettings(shellCommand = "second"),
            morseBindings = listOf(MorseBinding("0u", ActionType.NONE, CustomActionSettings(shellCommand = "third"))))
        val preview = ShellCommandPreview.build(settings)
        assertEquals(3, preview.total)
        assertTrue(preview.text.contains("single: first"))
        assertTrue(preview.text.contains("double: second"))
        assertTrue(preview.text.contains("morse:0u: third"))
        assertFalse(preview.truncated)
    }
    @Test fun includesInactiveChordDraftCommands() {
        val command = CustomActionSettings(shellCommand = "echo chord")
        val chord = com.slimenull.customsidebuttonfunctions.model.PhysicalChordBindings(
            volumeUpDown = com.slimenull.customsidebuttonfunctions.model.KeyBinding(custom = command))
        val defaults = AppSettings()
        val preview = ShellCommandPreview.build(defaults.copy(physicalKeys = defaults.physicalKeys.copy(chords = chord)))
        assertEquals(1, preview.total)
        assertTrue(preview.text.contains("chord:volume_up_down: echo chord"))
    }
    @Test fun escapesControlsAndBackslash() {
        val preview = ShellCommandPreview.build(AppSettings(singleCustom = CustomActionSettings(shellCommand = "a\nb\\c\u202E")))
        assertEquals("single: a\\nb\\\\c\\u202e", preview.text)
    }
    @Test fun limitCannotHideTheTruncationFlag() {
        val c = CustomActionSettings(shellCommand = "x".repeat(8192))
        val preview = ShellCommandPreview.build(AppSettings(singleCustom = c, doubleCustom = c))
        assertEquals(2, preview.total)
        assertTrue(preview.truncated)
        assertTrue(preview.text.length <= 12000)
    }
    @Test fun listsDraftCommandsEvenWhenModeInactive() {
        val cmd = CustomActionSettings(shellCommand = "echo draft")
        val keys = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfiles(
            left = com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfile(single = com.slimenull.customsidebuttonfunctions.model.KeyBinding(custom = cmd)),
            slideUp = com.slimenull.customsidebuttonfunctions.model.SlideBinding(binding = com.slimenull.customsidebuttonfunctions.model.KeyBinding(custom = cmd)))
        val preview = ShellCommandPreview.build(AppSettings(physicalKeys = keys))
        assertEquals(2, preview.total)
        assertTrue(preview.text.contains("left:single: echo draft"))
        assertTrue(preview.text.contains("slide_up: echo draft"))
    }
    @Test fun emptyCommands() {
        val preview = ShellCommandPreview.build(AppSettings())
        assertEquals(0, preview.total)
        assertEquals("", preview.text)
        assertFalse(preview.truncated)
    }
}
