package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.zeroui.kit.components.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.SwitchPreference

@Composable
internal fun WindowActionEditor(custom: CustomActionSettings, save: (CustomActionSettings) -> Unit) {
    val sizes = listOf(15 to 15, 30 to 30, 50 to 50, 70 to 70)
    val positions = listOf(0 to 0,50 to 0,100 to 0,0 to 50,50 to 50,100 to 50,0 to 100,50 to 100,100 to 100)
    var customSize by remember { mutableStateOf(false) }
    var customPosition by remember { mutableStateOf(false) }
    Text(stringResource(R.string.window_settings_warning))
    SwitchPreference(title = stringResource(R.string.window_bounds_enable), checked = custom.windowBoundsEnabled,
        onCheckedChange = { save(custom.copy(windowBoundsEnabled = it)) })
    if (!custom.windowBoundsEnabled) return
    val sizeNames = listOf(R.string.window_tiny,R.string.window_small,R.string.window_medium,R.string.window_large,R.string.window_custom).map { stringResource(it) }
    DropdownPreference(title = stringResource(R.string.window_size), items = sizeNames,
        selectedIndex = if (customSize) sizes.size else sizes.indexOf(custom.windowWidthPercent to custom.windowHeightPercent).let { if (it < 0) sizes.size else it },
        onSelectedIndexChange = { index ->
            customSize = index == sizes.size
            sizes.getOrNull(index)?.let { (w,h) -> save(custom.copy(windowWidthPercent=w, windowHeightPercent=h)) }
        })
    BoundsSlider(stringResource(R.string.window_width), custom.windowWidthPercent, 1f..100f) { save(custom.copy(windowWidthPercent=it)) }
    BoundsSlider(stringResource(R.string.window_height), custom.windowHeightPercent, 1f..100f) { save(custom.copy(windowHeightPercent=it)) }
    val posNames = listOf(R.string.window_tl,R.string.window_tc,R.string.window_tr,R.string.window_cl,R.string.window_cc,R.string.window_cr,R.string.window_bl,R.string.window_bc,R.string.window_br,R.string.window_custom).map { stringResource(it) }
    DropdownPreference(title=stringResource(R.string.window_position), items=posNames,
        selectedIndex=if (customPosition) positions.size else positions.indexOf(custom.windowXPercent to custom.windowYPercent).let { if (it < 0) positions.size else it },
        onSelectedIndexChange={ index ->
            customPosition = index == positions.size
            positions.getOrNull(index)?.let { (x,y) -> save(custom.copy(windowXPercent=x,windowYPercent=y)) }
        })
    BoundsSlider(stringResource(R.string.window_x),custom.windowXPercent,0f..100f) { save(custom.copy(windowXPercent=it)) }
    BoundsSlider(stringResource(R.string.window_y),custom.windowYPercent,0f..100f) { save(custom.copy(windowYPercent=it)) }
}
@Composable
private fun BoundsSlider(title: String, value: Int, range: ClosedFloatingPointRange<Float>, save: (Int)->Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(horizontal=12.dp)) {
        Text("$title: ${local.toInt()}%")
        Slider(value=local.coerceIn(range.start,range.endInclusive),onValueChange={local=it},valueRange=range,onValueChangeFinished={save(local.toInt())})
    }
}
