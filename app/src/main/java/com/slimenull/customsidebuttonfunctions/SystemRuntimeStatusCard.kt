package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.data.XposedServiceManager
import com.slimenull.customsidebuttonfunctions.status.RuntimeVersionPolicy
import com.zeroui.kit.components.ListCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Queries framework-reported versions only; never triggers a hot reload or restart. */
@Composable
internal fun SystemRuntimeStatusCard() {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<RuntimeVersionPolicy.Result?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    fun refresh() {
        if (busy) return
        busy = true
        scope.launch {
            val report = withContext(Dispatchers.IO) {
                val service = XposedServiceManager.xposedService ?: return@withContext null
                try {
                    val targets = service.runningTargets.map {
                        RuntimeVersionPolicy.Target(it.processName, it.uid, it.loadedVersionCode, it.state.name)
                    }
                    if (XposedServiceManager.xposedService !== service) null
                    else RuntimeVersionPolicy.evaluate(BuildConfig.VERSION_CODE.toLong(), targets)
                } catch (_: Exception) { null } catch (_: LinkageError) { null }
            }
            result = report
            unavailable = report == null
            busy = false
        }
    }
    LaunchedEffect(Unit) { refresh() }
    val message = when {
        busy -> stringResource(R.string.runtime_checking)
        unavailable -> stringResource(R.string.runtime_unavailable)
        result == null -> stringResource(R.string.runtime_unavailable)
        result!!.status == RuntimeVersionPolicy.Status.CURRENT_REPORTED -> stringResource(R.string.runtime_current, result!!.installedVersion)
        result!!.status == RuntimeVersionPolicy.Status.STALE -> stringResource(R.string.runtime_stale, result!!.loadedVersion ?: 0, result!!.installedVersion)
        result!!.status == RuntimeVersionPolicy.Status.RELOADING -> stringResource(R.string.runtime_reloading)
        result!!.status == RuntimeVersionPolicy.Status.FAILED -> stringResource(R.string.runtime_failed)
        result!!.status == RuntimeVersionPolicy.Status.NOT_FOUND -> stringResource(R.string.runtime_missing)
        else -> stringResource(R.string.runtime_unavailable)
    }
    ListCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.runtime_title))
            Text(message)
            OutlinedButton(enabled = !busy, onClick = ::refresh) { Text(stringResource(R.string.runtime_refresh)) }
        }
    }
}
