package com.sukisu.nova.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Compatibility bridge: SukiSU's background image preferences are not ported yet.
@Composable
fun backgroundAwareCardColors(
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    contentColor: Color = MiuixTheme.colorScheme.onSurfaceContainer,
): CardColors = CardDefaults.defaultColors(color = color, contentColor = contentColor)
