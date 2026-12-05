package com.slimenull.customsidebuttonfunctions.model

data class CustomActionSettings(
    val commonAction: CommonAction = CommonAction.WECHAT_PAY,
    val activityPackage: String = "",
    val activityClass: String = "",
    val activityAction: String = "",
    val launchInSmallWindow: Boolean = false,
    val urlScheme: String = "",
    val xiaobuShortcutId: String = "",
    val shellCommand: String = "",
    val shellToastEnabled: Boolean = true,
    val windowBoundsEnabled: Boolean = false,
    val windowWidthPercent: Int = 50,
    val windowHeightPercent: Int = 50,
    val windowXPercent: Int = 50,
    val windowYPercent: Int = 50
)
