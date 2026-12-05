package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.ZeroPageFrame

@Composable
internal fun PhysicalChordScreen(settings: AppSettings, persist: (AppSettings) -> Unit, back: () -> Unit) {
    val margin = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    val pairs = listOf(
        PhysicalChord.LEFT_RIGHT to R.string.physical_chord_left_right,
        PhysicalChord.LEFT_VOLUME_UP to R.string.physical_chord_left_up,
        PhysicalChord.LEFT_VOLUME_DOWN to R.string.physical_chord_left_down,
        PhysicalChord.RIGHT_VOLUME_UP to R.string.physical_chord_right_up,
        PhysicalChord.RIGHT_VOLUME_DOWN to R.string.physical_chord_right_down,
        PhysicalChord.VOLUME_UP_DOWN to R.string.physical_chord_up_down
    )
    ZeroPageFrame(title = stringResource(R.string.physical_chords_title), onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { ListCard(margin) { ListRow(title = stringResource(R.string.physical_chords_title), summary = stringResource(R.string.physical_chord_info)) } }
            pairs.forEach { (chord, label) ->
                item { SectionTitle(stringResource(label)) }
                item { BindingEditor(settings.physicalKeys.chords.binding(chord), margin) { binding ->
                    val keys = settings.physicalKeys
                    persist(settings.copy(physicalKeys = keys.copy(chords = keys.chords.withBinding(chord, binding))))
                } }
            }
        }
    }
}
