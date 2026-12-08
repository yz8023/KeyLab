# KeyLab 接口与契约

当前版本：`0.7.4`，code 20。本项目接口以进程内调用、LibXposed 远程文件、Android 系统 hook 和受限诊断广播为主。下列源码路径均相对 `app/src/main/java/com/slimenull/customsidebuttonfunctions/`。当前整改及验证记录见 `RELEASE_0.7.4.md`，固定签名流程见 `RELEASE_SIGNING.md`；0.7.3 及更早验证保留为历史记录。

0.7.3 保留既有配置与 settings/runtime 算法。当前旧方案下 `PHYSICAL_LEFT` 直达 `LegacySideScreen`，其他单键直接编辑单击/双击/长按并提示未启用草稿；详情方案卡、音量跳转混合页及 `BindingEditor` 重复能力说明已移除。legacy 组合从 `Other` 独立到“组合键配置”页。

## 设置和备份

| 接口 | 契约 |
| --- | --- |
| `data/SettingsStore.kt` | 本地设置与 LibXposed 远程完整快照；远程文件名 `settings.json` |
| `data/RemoteSettingsCodec.kt` | 有界 UTF-8 JSON 解析，拒绝非法编码、尾随内容及非法主开关；缺失旧动作字段归为 `NONE` |
| `data/SettingsBackup.kt` | 备份格式 version 7，输入上限 256 KiB；负责物理键配置规范化及迁移 |
| `xposed/SettingsReader.loadFreshOrNull()` | 获取新鲜远程快照；不可读或非法时返回 `null` |
| `xposed/SettingsReader.load()` | 读取失败回退至默认 `AppSettings()` |
| `data/XposedServiceManager.isModuleActive` | 表示应用侧 Xposed service 已绑定 |
| `status/BridgeRuntimeClient.query(context)` | 查询系统桥快照，返回 AVAILABLE / TIMEOUT / UNAVAILABLE；5 秒超时并清理本次接收器 |

本地保存、远程同步、system_server 应用新配置分别具有独立状态。UI 配置冲突提示基于 `MultiKeySettingsPolicy` 检查旧动作、摩斯、旧组合、光标配置；首页另执行实时桥查询。

`BridgeRuntimeProtocol` 当前 VERSION=2，使用固定请求/回复 action、应用 signature 权限及 32 个十六进制字符组成的随机 nonce，严格匹配字段集合及协议版本。系统端 `BridgeRuntimeStatus` 返回 UNKNOWN / STARTING / RUNNING / STOPPED、停止原因、三个固定来源、`requiredSources` 及系统配置快照。来源状态为 UNKNOWN / IDLE / STARTING / READY / DRAINING / MISSING / STOPPED；`requiredSources` 在线上传输 Source 枚举名 POLICY_RELAY / LEFT / RIGHT，对应显示名 policy-relay / gpio-keys / cs_press。缺失判断仅包含当前需求内的非 READY 来源。STOPPED 在当前系统进程保留首次原因。应用在 API 34 以上核验系统发送 UID；查询结束、超时或取消时注销接收器。

模块代码和协议升级后需完整重启设备加载系统侧实现，再核对加载版本；旧进程协议不匹配可能表现为 5 秒查询超时。状态查询保持只读，应用当前没有内置热重启执行入口。

无效旧语言值回退为跟随系统。中文资源声明 `tools:locale`，应用 `resourceConfigurations` 限定 en/zh，供 lint 正确建立语言模型；较新的 `localeFilters` 单独使用仍无法过滤 lint。

## 输入路由

`xposed/RawInputDiscovery.resolve(name)` 返回唯一 event 名称或失败原因；优先读取 sysfs，缺失时从内核 proc 注册表精确匹配名称和 handler，sysfs 多候选直接拒绝。`status/RuntimeVersionPolicy.query` 返回 API 能力、版本判定和查询异常，加载版本只采纳框架精确的 system_server/1000 记录。`data/XposedServiceManager.connection` 提供连接与递增代次，防止旧查询覆盖新状态。

| 接口 | 输入与结果 |
| --- | --- |
| `gesture/LegacySideSettingsPolicy.isCurrent(snapshot, fresh)` | 校验主开关、四键开关、运行模式及快照相等；旧手势执行前检查 |
| `gesture/VolumeBridgeRoutePolicy.configure(next)` | 配置变化且仍有按键按住时进入等待释放状态；调用者取消已排队动作 |
| `gesture/VolumeBridgeRoutePolicy.observe(edge)` | 返回 `NONE` / `LEGACY` / `MULTI_KEY` 和 `invalid`；路由归属持续到全释放 |
| `gesture/PhysicalKeyConfigurationPolicy.requiredSources(settings)` | 主开关及四键方案开启时，由非 NONE 单键动作和双键成员计算需求；空绑定返回空集，有需求包含电源 policy-relay，并按左/右绑定加入 raw 来源；滑动使用独立路径 |
| `gesture/PhysicalKeyConfigurationPolicy.observes(settings, key)` | 有效开关、无旧方案冲突且该键存在绑定需求时允许 raw 观察 |
| `gesture/RawKeyDemandSession` | 撤销需求时排空，保留本次按压归属及释放，期间重启需求仍完成原配对 |
| `xposed/InputEventTime.acceptOrderedMillis(converted, lastHighWater)` | 初始高水位为 INVALID；检查转换后 uptime 毫秒，允许最多 1 ms 回退并返回 max(converted, lastHighWater)，超界或非法值返回 INVALID；左右 raw 及滑动共用 |
| `gesture/PhysicalChordEditPolicy.save(...)` | 草稿保存事务；返回新设置或 SAME_KEY / OCCUPIED / STALE / LEGACY_CONFLICT / EMPTY_NEW_BINDING，移动同时清空原槽 |
| `xposed/MultiKeyPolicyBridge.fail()` | 停止桥、使 generation 失效并安排 runtime 停止；raw stream 失败/中断调用此入口 |
| `xposed/ActionDispatchRoute` | 固定来源 `legacy`、`physical`、`volume`、`camera` |

候选四键/滑动路径保留原厂输入。电源安全 fence、来源过滤及延迟取消覆盖软件条件；设备来源、时钟、掉包、紧急组合和原厂行为仍需真机验收。

时序检查以转换后的 uptime 高水位应对 realtime 回拨及转换采样偏差。`toUptimeMillis` 仍独立执行 500 ms 新鲜度、未来时间、溢出及唯一时钟匹配校验；1 ms 排序容差作用于通过转换校验的结果。

禁用状态下被动收到的非法音量事件已避免永久停止桥；已归属按压仍严格校验。历史记录中 2 个音量路由回归已通过，code18 主机单测汇总见当前与历史验证，设备行为待核验。

## 窗口厂商接口

`xposed/TaskWindowRequestMethod` 按当前分支准备调用；`Prepared.invoke()` 单次派发，返回 void 映射 SENT，boolean/Boolean 映射 ACCEPTED / REJECTED，null Boolean 或异常保留错误。接口如下：

| 分支 | 准备入口与反射方法 | 结果/约束 |
| --- | --- | --- |
| 进入自定义 bounds 小窗 | `entry(...)` → `startFlexibleWindowForRecentTasks(int, Rect)` | PLG110 / SDK 36；回执与实际结果分开 |
| 进入普通小窗 | `entry(...)` → `toggleFlexibleWindow(IBinder, int, boolean, boolean)` | 传 null token、taskId、true、true；用户交接的本机厂商实现证据支持 null+taskId，实际结果继续按目标任务观察 |
| 恢复全屏 | `transaction(..., fullscreen=true, onTop=true)` → `WindowOrganizer.applyTransaction(WCT)` | API 31+ 精确容器；mode=1、空 bounds、setHidden(false)、reorder(true) |
| 后台收起 | `transaction(..., fullscreen=false, onTop=false)` | API 31+；setHidden(true)、reorder(false) |
| MINI | `mini(...)` → `notifyFlexibleTaskEvent(int, int, Bundle)` | 事件 2002；形态及边缘收起语义待核验 |

厂商入口宿主类为 `android.app.OplusActivityTaskManager`。`CurrentTaskWindowAction` 在准备及派发前重读设置、任务、锁屏和亮屏状态；任务快照、查询和交换包含 API 29 守卫。`TaskWindowGuard` 以 task/user/display/activityType 及容器 token（可用时）复核身份，token 缺失的路径使用组件身份。观察支持可见性字段及厂商 getter 读取。

`TaskWindowGuard.requestWithTarget` 在 false/异常后仍保留已尝试目标；`verify` 按 taskId 只读复核，生产调用最多 21 次、间隔 100 ms。Result 为 VERIFIED / REQUESTED / UNKNOWN / UNSAFE_OR_UNSUPPORTED / TARGET_CHANGED / SERVICE_UNAVAILABLE / REJECTED / FAILED；VERIFIED 要求同一身份达到可见的目标模式。

`TaskWindowSwapGuard` 返回 VERIFIED / ROLLED_BACK / UNSAFE / CHANGED / FIRST_REJECTED / SENT_UNVERIFIED / UNKNOWN / PARTIAL / FAILED。交换处理第一步隐藏旧小窗的情况，复核 token 后恢复原容器；第二步明确拒绝且两任务仍符合补偿条件时允许一次补偿，最终同时复核两任务。`HiddenTaskWindowGuard.pending` 在收起前保存进程内记录，异常和延迟隐藏保留记录；恢复要求精确 token/身份和隐藏状态，恢复确认后清除。`window_stage` 日志包含 request/action/stage/task/ack 及异常。所有实际窗口效果待设备核验。

## 变焦边界

0.7.4 首批整改新增 `ActionResult` 和 `TorchRequestState`，统一派发/确认/不可用/拒绝/失败结果。手电每次读取真实状态，只有派发后的目标回调允许成功反馈。隐藏任务新增 Observation 区分未知查询、完整查询缺失和已读身份，确认失效或同容器恢复可见全屏时清理记录，未知时保留。详情与验证范围见 `REMEDIATION_0.7.3.md`。

`zoom/CameraZoomSessionRunner.run(...)` 接收已独立验证的 `CameraSessionLease`、方向、强度、时长、时钟和 injector，返回 `TargetedPinchDispatcher.Result`。生产观察路径遇到 Zoom 意图时阻止执行。可信相机预览区域、窗口身份、实际 touch 监视、原厂与第三方兼容性均待完成。

## 诊断接口

`gesture/SystemDiagnosticProtocol` 使用 action `com.arena.sidekeylab.SYSTEM_DIAGNOSTIC_EVENT`、目标包 `com.arena.sidekeylab`、发送方权限 `android.permission.DUMP`。来源限定 `policy-relay` / `vendor-strategy`，键码限定 24–26 或 765–783，并校验 scan、action、repeat 和时间字段；该协议只传递元数据。

`MainActivity` 用公开 `Window.Callback.dispatchKeyEvent` 写入应用诊断缓冲并调用原 callback。`ActionRouteStatusLog` 与音量状态日志提供有限路由证据，日志的完整性、真实性和动作结果需分别评估。本文仅描述接口，原始用户诊断和凭据由所有者私下保管。

| 连续测试接口 | 契约 |
| --- | --- |
| `diagnostic/DiagnosticSessionController.start/resume/select/result/note/finish` | 应用级 scope、Mutex 串行命令及 StateFlow 状态；页间切换保持会话；INPUT 要求关闭主开关，ACTION 要求开启，电源仅用于 INPUT；项目选择和预期动作保持记录用途 |
| `diagnostic/DiagnosticSession` | session/attempt ID、配置、墙钟/uptime、用户结果、备注及来源证据；恢复标记 INTERRUPTED，继续时保留缺口及 uptime 分段 |
| `diagnostic/DiagnosticSessionStore` | 私有版本化二进制检查点；临时写入、fd.sync、替换；单会话估算 2 MiB、100 次尝试、采集阈值 12000 条，文件上限 4 MiB、总预算 16 MiB，替换预留空间 |
| `diagnostic/DiagnosticSessionController.export(uri)` | 结束录制后通过 SAF 写入全部已存会话 UTF-8 文本；CreateDocument MIME 为 text/plain；取消选择保持当前状态；输出/存储错误可见 |
| `diagnostic/DiagnosticSessionController.note(attemptId, value)` | 经 command 的 Mutex 串行更新当前活动尝试；最多 2000 字符，500 ms 防抖落盘；UI 即时草稿按尝试身份显示 |
| `diagnostic/DiagnosticSessionStore.markExported(sessions)` | 完整输出流成功关闭后，给已终止且 restoreDiagnostic=false 的归档记录编码内容 SHA-256；内容变化时 save 撤销凭证 |
| `diagnostic/DiagnosticSessionController.clearExported()` | 用户确认后调用；当前录制或诊断恢复待处理时阻止清理；Store 复核指纹后清理内容匹配的已导出归档，随后重新加载剩余归档 |

采样每秒读取 app-window、system-relay、logcat、raw-key、raw-axis 和框架连接增量；记录接收边界、状态及 gapPossible。主开关失去模式前提时中断会话；临时 diagnosticEnabled 开启和恢复各记录本地/远程结果。检查点恢复与持续采集分别具有证据范围；用户结果、接收日志和动作执行效果分别验收。

导出指纹凭证及 exportedCount 为应用进程内状态，进程重启后需重新导出。清理需确认对话框，保留已修改、正在录制或诊断恢复待处理的归档；写入或关闭失败时该次导出保持无新增凭证。备注、采样、导出和清理通过同一命令锁串行执行。

## 当前与历史验证

0.7.3 / code19：27 类、260 个单测通过；Release 组装成功；Release lint 为 0 errors、261 warnings、6 hints。版本、固定签名、源码 ZIP 及 8 个附件检查通过，真机交互及实体按键效果待核验。

### 0.7.2 历史验证

0.7.2 / code18：32 个独立 Java 入口通过；`:app:testDebugUnitTest` 通过 27 类、260 tests，failures / errors / skipped 均为 0；`:app:assembleRelease` 成功；`:app:lintRelease` 为 0 errors、253 warnings、6 hints。终端 `term_1796556738983_42` 退出 0，`BUILD SUCCESSFUL`，耗时 5 分 44 秒，日志 `/tmp/terminal_term_1796556738983_42.log`。Debug lint 本轮未运行，Debug 组装本轮无独立执行结果记录。APK 元数据、固定签名、APK 摘要及本次打包快照附件检查通过，日志 `/tmp/terminal_term_1796557556085_43.log`；最终文档需重新归档，发布状态为待发布，SAF/确认清理及设备实际行为待核验。以下保留 rc1 历史结果，rc2 至 rc4 结果见 `DEVELOPER_GUIDE.md`。

2026-12-05：`:app:testDebugUnitTest` 通过 17 个测试类、164 个用例，失败/错误/跳过均为 0；独立 Java 31 个入口通过（临时免清理 runner，相同生产及测试源码）。`:app:lintDebug` 为 0 errors、226 warnings、4 hints；`:app:assembleRelease` 与 `lintVitalRelease` 通过临时 init 以 unsigned 方式成功。完整构建日志 `/tmp/opencode/keylab-android/rc1-final-build.log`，终端 `term_1796504734262_14` 退出 0，耗时 9 分 46 秒。

完整 Release lint（2026-12-05）：`:app:lintRelease` 成功，`lint-results-release.txt` 为 0 errors、220 warnings、4 hints；终端 `term_1796505370634_15` 退出 0，耗时 3 分 51 秒，日志 `/tmp/opencode/keylab-android/rc1-lint-release.log`。候选目录内 APK 元数据及签名检查已完成：`aapt` 确认包名 `com.arena.sidekeylab`、版本 `0.7.2-rc1` / 14、minSdk 26、targetSdk 35、compileSdk 37、语言 default/en/zh，签名检查符合 unsigned 预期。

公开预发行及最新主机检查记录见 `DEVELOPER_GUIDE.md`。当前工作区包含发布后增量。目标设备、原签名材料、可信变焦来源以及设备窗口和紧急组合验收待完成；桥运行状态查询与交换补偿已接线，需设备验证。
