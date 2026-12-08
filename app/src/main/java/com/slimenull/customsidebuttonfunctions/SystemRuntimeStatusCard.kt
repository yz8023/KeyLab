package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.slimenull.customsidebuttonfunctions.data.XposedServiceManager
import com.slimenull.customsidebuttonfunctions.status.RuntimeVersionPolicy
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeClient
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as BridgeProtocol
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.Icon
import com.zeroui.kit.components.Text
import com.zeroui.kit.components.TextButton
import com.zeroui.kit.theme.ZeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Framework versions and independently refreshed, read-only system bridge observations. */
@Composable
internal fun SystemRuntimeStatusCard() {
    val connection by XposedServiceManager.connection.collectAsState()
    var versionRefresh by remember { mutableStateOf(0) }
    var query by remember(connection, versionRefresh) {
        mutableStateOf<RuntimeVersionPolicy.QueryResult?>(null)
    }
    val busy = connection.service != null && query == null
    val result = query?.result
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    fun text(zh: String, en: String) = if (chinese) zh else en
    var bridge by remember { mutableStateOf<BridgeRuntimeClient.Result?>(null) }
    var bridgeBusy by remember { mutableStateOf(false) }
    var bridgeRefresh by remember { mutableStateOf(0) }
    LaunchedEffect(connection, lifecycle, versionRefresh) {
        val requestedConnection = connection
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            query = null
            val service = requestedConnection.service ?: return@repeatOnLifecycle
            try {
                val report = withContext(Dispatchers.IO) {
                    RuntimeVersionPolicy.query(BuildConfig.VERSION_CODE.toLong(), { service.apiVersion }) {
                        service.runningTargets.map {
                            RuntimeVersionPolicy.Target(it.processName, it.uid, it.loadedVersionCode, it.state.name)
                        }
                    }
                }
                // A reply belongs only to the connection generation that requested it.
                if (XposedServiceManager.connection.value == requestedConnection) query = report
                awaitCancellation()
            } finally {
                query = null
            }
        }
    }
    LaunchedEffect(context, lifecycle, bridgeRefresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    bridge = null
                    bridgeBusy = true
                    bridge = BridgeRuntimeClient.query(context)
                    bridgeBusy = false
                    delay(BridgeProtocol.TIMEOUT_MS)
                }
            } finally {
                bridge = null
                bridgeBusy = false
            }
        }
    }
    val message = when {
        busy -> stringResource(R.string.runtime_checking)
        connection.service == null -> text("服务未连接，加载版本未知", "Service disconnected; loaded version unknown")
        query?.status == RuntimeVersionPolicy.QueryStatus.API_UNSUPPORTED -> text("框架不支持版本查询 API，加载版本未知", "Version query API unsupported; loaded version unknown")
        query?.status == RuntimeVersionPolicy.QueryStatus.API_INCOMPATIBLE -> text("版本查询接口不兼容，加载版本未知", "Version query API incompatible; loaded version unknown")
        query?.status == RuntimeVersionPolicy.QueryStatus.QUERY_FAILED -> text("版本查询失败，加载版本未知", "Version query failed; loaded version unknown")
        result == null -> stringResource(R.string.runtime_unavailable)
        result!!.status == RuntimeVersionPolicy.Status.CURRENT_REPORTED -> stringResource(R.string.runtime_current, result!!.installedVersion)
        result!!.status == RuntimeVersionPolicy.Status.STALE -> stringResource(R.string.runtime_stale, result!!.loadedVersion!!, result!!.installedVersion)
        result!!.status == RuntimeVersionPolicy.Status.RELOADING -> stringResource(R.string.runtime_reloading)
        result!!.status == RuntimeVersionPolicy.Status.FAILED -> stringResource(R.string.runtime_failed)
        result!!.status == RuntimeVersionPolicy.Status.NOT_FOUND -> stringResource(R.string.runtime_missing)
        result!!.status == RuntimeVersionPolicy.Status.AMBIGUOUS -> text("框架返回多个 system_server 记录，加载版本无法确认", "Multiple system_server records; loaded version ambiguous")
        result!!.status == RuntimeVersionPolicy.Status.UNKNOWN -> text("框架返回未知状态或无效版本号，加载版本无法确认", "Framework reported an unknown state or invalid version; loaded version unconfirmed")
        else -> stringResource(R.string.runtime_unavailable)
    }
    ListCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Info, contentDescription = null, tint = ZeroTheme.colors.accent,
                    modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.runtime_title), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            }
            Text(text("模块加载版本（独立于桥状态）：", "Loaded module version (independent of bridge state): ") + message,
                color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
            Text(text("Xposed 服务：", "Xposed service: ") +
                if (connection.service == null) text("未连接", "disconnected") else text("已连接", "connected"),
                color = ZeroTheme.colors.contentMuted, fontSize = 12.sp)
            val apiSupport = when (query?.status) {
                RuntimeVersionPolicy.QueryStatus.AVAILABLE -> text("支持", "supported")
                RuntimeVersionPolicy.QueryStatus.API_UNSUPPORTED -> text("不支持", "unsupported")
                RuntimeVersionPolicy.QueryStatus.API_INCOMPATIBLE -> text("接口不兼容", "incompatible")
                RuntimeVersionPolicy.QueryStatus.QUERY_FAILED -> if ((query?.apiVersion ?: 0) >= 102)
                    text("框架声明支持，调用失败", "framework declares support; call failed")
                    else text("尚未确认", "unconfirmed")
                else -> text("尚未确认", "unconfirmed")
            }
            Text(text("版本查询 API（要求 102）：", "Version query API (requires 102): ") + apiSupport +
                "; service API=" + (query?.apiVersion?.toString() ?: text("未知", "unknown")),
                color = ZeroTheme.colors.contentMuted, fontSize = 12.sp)
            query?.failure?.let { failure ->
                Text(text("查询失败原因：", "Query failure: ") + failure,
                    color = ZeroTheme.colors.contentMuted, fontSize = 12.sp)
            }
            val snapshot = bridge?.snapshot
            val bridgeMessage = when {
                bridgeBusy || bridge == null -> text("桥运行状态：查询中，旧结果已失效", "Bridge: checking; previous result expired")
                bridge?.status == BridgeRuntimeClient.Status.TIMEOUT -> text("桥运行状态：5 秒超时，状态已失效", "Bridge: 5-second timeout; status expired")
                snapshot == null -> text("桥运行状态：查询不可用，状态已失效", "Bridge: query unavailable; status expired")
                !snapshot.settingsAvailable -> text("四键桥：系统配置读取失败", "Four-key bridge: system settings unavailable")
                !snapshot.enabled || !snapshot.multikey -> text("四键桥：配置未启用", "Four-key bridge: disabled in settings")
                snapshot.requiredSources.isEmpty() -> text("四键桥：尚未配置按键或组合动作", "Four-key bridge: no key or chord actions configured")
                snapshot.state == BridgeProtocol.State.STOPPED -> text("四键桥：已停止", "Four-key bridge: stopped")
                !snapshot.deviceSupported -> text("四键桥：设备或系统版本未支持", "Four-key bridge: unsupported device or OS")
                snapshot.conflicts.isNotEmpty() -> text("四键桥：配置冲突", "Four-key bridge: configuration conflict")
                snapshot.missingSources.isNotEmpty() -> text("四键桥：来源尚未就绪", "Four-key bridge: sources not ready")
                snapshot.state == BridgeProtocol.State.RUNNING -> text("四键桥：运行中", "Four-key bridge: running")
                snapshot.state == BridgeProtocol.State.STARTING -> text("四键桥：启动中", "Four-key bridge: starting")
                else -> text("四键桥：运行状态未知", "Four-key bridge: runtime state unknown")
            }
            Text(bridgeMessage, color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
            if (snapshot != null) {
                Text(text("系统快照", "System snapshot") + ": state=${snapshot.state.name}, " +
                    "settingsAvailable=${snapshot.settingsAvailable}, enabled=${snapshot.enabled}, " +
                    "multikey=${snapshot.multikey}, deviceSupported=${snapshot.deviceSupported}",
                    color = ZeroTheme.colors.contentMuted, fontSize = 12.sp)
                if (snapshot.reason != BridgeProtocol.Reason.NONE && snapshot.requiredSources.isNotEmpty()) {
                    Text(text("停止原因：", "Stop reason: ") + snapshot.reason.name,
                        color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
                }
                if (snapshot.enabled && snapshot.multikey && snapshot.conflicts.isNotEmpty()) {
                    Text(text("冲突：", "Conflicts: ") + snapshot.conflicts.joinToString { it.name },
                        color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
                }
                Text(text("来源：", "Sources: ") + BridgeProtocol.Source.entries.joinToString {
                    "${it.wireName}=" + if (it in snapshot.requiredSources)
                        snapshot.sources.getValue(it).name else text("当前配置无需使用", "not required")
                }, color = ZeroTheme.colors.contentMuted, fontSize = 12.sp)
                if (snapshot.missingSources.isNotEmpty()) {
                    Text(text("缺失或未就绪来源：", "Missing or unready sources: ") +
                        snapshot.missingSources.joinToString { it.wireName },
                        color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
                }
            }
            TextButton(text = stringResource(R.string.runtime_refresh), enabled = !busy && !bridgeBusy, onClick = {
                versionRefresh++
                bridge = null
                bridgeBusy = true
                bridgeRefresh++
            })
        }
    }
}
