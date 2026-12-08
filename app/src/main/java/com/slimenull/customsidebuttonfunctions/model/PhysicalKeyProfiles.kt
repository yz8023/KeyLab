package com.slimenull.customsidebuttonfunctions.model

/** Four physical inputs; configured actions determine which opt-in sources are needed. */
enum class PhysicalKey { LEFT, RIGHT, VOLUME_UP, VOLUME_DOWN }

data class KeyBinding(
    val action: ActionType = ActionType.NONE,
    val custom: CustomActionSettings = CustomActionSettings(),
    val allowScreenOff: Boolean = false,
    val wakeScreen: Boolean = false,
    val vibrate: Boolean = false
)

data class PhysicalKeyProfile(
    val single: KeyBinding = KeyBinding(),
    val double: KeyBinding = KeyBinding(),
    val long: KeyBinding = KeyBinding(),
    val doubleWindowMs: Long = 300,
    val longPressMs: Long = 600
)


/** Power is intentionally not a configurable chord member. */
enum class PhysicalChord(val first: PhysicalKey, val second: PhysicalKey) {
    LEFT_RIGHT(PhysicalKey.LEFT, PhysicalKey.RIGHT),
    LEFT_VOLUME_UP(PhysicalKey.LEFT, PhysicalKey.VOLUME_UP),
    LEFT_VOLUME_DOWN(PhysicalKey.LEFT, PhysicalKey.VOLUME_DOWN),
    RIGHT_VOLUME_UP(PhysicalKey.RIGHT, PhysicalKey.VOLUME_UP),
    RIGHT_VOLUME_DOWN(PhysicalKey.RIGHT, PhysicalKey.VOLUME_DOWN),
    VOLUME_UP_DOWN(PhysicalKey.VOLUME_UP, PhysicalKey.VOLUME_DOWN);

    companion object {
        fun of(a: PhysicalKey, b: PhysicalKey): PhysicalChord? = entries.firstOrNull {
            (it.first == a && it.second == b) || (it.first == b && it.second == a)
        }
    }
}

data class PhysicalChordBindings(
    val leftRight: KeyBinding = KeyBinding(),
    val leftVolumeUp: KeyBinding = KeyBinding(),
    val leftVolumeDown: KeyBinding = KeyBinding(),
    val rightVolumeUp: KeyBinding = KeyBinding(),
    val rightVolumeDown: KeyBinding = KeyBinding(),
    val volumeUpDown: KeyBinding = KeyBinding()
) {
    fun binding(chord: PhysicalChord): KeyBinding = when (chord) {
        PhysicalChord.LEFT_RIGHT -> leftRight
        PhysicalChord.LEFT_VOLUME_UP -> leftVolumeUp
        PhysicalChord.LEFT_VOLUME_DOWN -> leftVolumeDown
        PhysicalChord.RIGHT_VOLUME_UP -> rightVolumeUp
        PhysicalChord.RIGHT_VOLUME_DOWN -> rightVolumeDown
        PhysicalChord.VOLUME_UP_DOWN -> volumeUpDown
    }
    fun withBinding(chord: PhysicalChord, value: KeyBinding): PhysicalChordBindings = when (chord) {
        PhysicalChord.LEFT_RIGHT -> copy(leftRight = value)
        PhysicalChord.LEFT_VOLUME_UP -> copy(leftVolumeUp = value)
        PhysicalChord.LEFT_VOLUME_DOWN -> copy(leftVolumeDown = value)
        PhysicalChord.RIGHT_VOLUME_UP -> copy(rightVolumeUp = value)
        PhysicalChord.RIGHT_VOLUME_DOWN -> copy(rightVolumeDown = value)
        PhysicalChord.VOLUME_UP_DOWN -> copy(volumeUpDown = value)
    }
}

enum class SlideMode { ACTION, CAMERA_ZOOM_IN, CAMERA_ZOOM_OUT }
data class SlideBinding(val mode: SlideMode = SlideMode.ACTION, val binding: KeyBinding = KeyBinding())

data class PhysicalKeyProfiles(
    val left: PhysicalKeyProfile = PhysicalKeyProfile(),
    val right: PhysicalKeyProfile = PhysicalKeyProfile(),
    val volumeUp: PhysicalKeyProfile = PhysicalKeyProfile(),
    val volumeDown: PhysicalKeyProfile = PhysicalKeyProfile(),
    val chords: PhysicalChordBindings = PhysicalChordBindings(),
    val slideUp: SlideBinding = SlideBinding(),
    val slideDown: SlideBinding = SlideBinding()
) {
    fun profile(key: PhysicalKey): PhysicalKeyProfile = when (key) {
        PhysicalKey.LEFT -> left
        PhysicalKey.RIGHT -> right
        PhysicalKey.VOLUME_UP -> volumeUp
        PhysicalKey.VOLUME_DOWN -> volumeDown
    }
    fun withProfile(key: PhysicalKey, value: PhysicalKeyProfile): PhysicalKeyProfiles = when (key) {
        PhysicalKey.LEFT -> copy(left = value)
        PhysicalKey.RIGHT -> copy(right = value)
        PhysicalKey.VOLUME_UP -> copy(volumeUp = value)
        PhysicalKey.VOLUME_DOWN -> copy(volumeDown = value)
    }
}
