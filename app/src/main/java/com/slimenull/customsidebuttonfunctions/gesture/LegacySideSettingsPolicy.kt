package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.OperationMode

/** A legacy gesture keeps its original configuration until completion or cancellation. */
internal object LegacySideSettingsPolicy {
    fun isCurrent(snapshot: AppSettings, fresh: AppSettings?): Boolean =
        fresh != null && fresh.enabled && !fresh.multiKeyActionsEnabled &&
            fresh.operationMode != OperationMode.DISABLED && fresh == snapshot
}
