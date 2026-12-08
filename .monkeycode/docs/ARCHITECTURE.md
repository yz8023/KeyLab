# KeyLab 架构

## 范围与技术栈

当前版本为 `0.7.4`（code 20），应用 ID 为 `com.arena.sidekeylab`，源码 namespace 为 `com.slimenull.customsidebuttonfunctions`。`:app` 是主模块，`:kit` 是 `com.zeroui.kit` Compose 组件库；主应用含 `com.zeroui.template` UI 宿主。当前首批整改及验证状态见 `RELEASE_0.7.4.md`；0.7.3、0.7.2 及 rc1 至 rc4 的验证保留为历史记录。

主应用 compileSdk 37、targetSdk 35、minSdk 26，Java/Kotlin JVM 目标 21；Gradle wrapper 9.3.1、AGP 9.1.1、Kotlin 2.4.20。依赖包括 Compose、Miuix/Material 3、libxposed API/service 102 和 Shizuku 13.1.5。`:kit` 的 minSdk 为 24，应用安装下限仍为 26。

## 模块和进程

| 位置 | 职责 |
| --- | --- |
| `app/src/main/java/com/slimenull/customsidebuttonfunctions/` | `MainActivity`、配置 UI、诊断、Shell 执行入口 |
| 同目录 `model/`、`data/` | 设置模型、本地保存、远程快照、备份迁移 |
| 同目录 `xposed/` | Xposed 入口、系统 policy hook、输入观察和 Android 动作执行 |
| 同目录 `gesture/` | Java/Kotlin 手势识别、仲裁、来源校验、安全过滤、窗口守卫 |
| 同目录 `zoom/` | 目标捏合规划、会话租约与派发原型 |
| 同目录 `diagnostic/` | 应用级连续测试会话、私有检查点、恢复及 SAF 文本导出 |
| `kit/` | ZeroUI 通用组件与主题 |
| `tests/`、`app/src/test/` | 独立 Java 回归入口、Android Gradle 单元测试 |

```mermaid
flowchart LR
    UI["MainActivity / ZeroUIHost"] --> Store["SettingsStore / SettingsBackup"]
    Store --> Remote["LibXposed settings.json"]
    Remote --> Reader["SettingsReader"]
    Entry["XposedEntry / SideKeyModule"] --> Bridges["legacy / physical / volume / camera"]
    Reader --> Bridges
    Bridges --> Runtime["gesture engines / runtime / guards"]
    Runtime --> Execute["ActionExecutor"]
    Execute --> Window["CurrentTaskWindowAction"]
    Execute --> Shell["ShellCommandRunner"]
```

配置 UI 位于应用进程；系统 policy hook 和 raw 观察负责系统侧输入。`XposedServiceManager` 提供应用侧服务绑定状态。首页另由 `BridgeRuntimeClient` 查询 `BridgeRuntimeStatus`，显示系统进程记录的桥、来源及停止原因，随机 nonce 与 5 秒超时约束单次结果。

当前运行状态协议为 v2，系统快照增加 `requiredSources`，来源状态增加 IDLE/DRAINING。模块更新后需完整重启设备并核对 system_server 加载版本，旧系统代码与新应用的协议差异可能导致超时。应用当前没有内置热重启执行入口；状态查询保持只读，STOPPED 在本次系统进程中保持终止及首次原因。配置本地保存、远程同步和运行时应用分别呈现。

## 输入与执行

0.7.4 首批整改：`ActionResult` 为动作派发与确认提供独立状态，成功反馈仅由观察确认触发；`TorchRequestState` 使用真实状态回调、单请求和超时管理手电。隐藏任务记录区分未知查询、确认失效与同容器恢复可见全屏，旧变焦草稿可见并标明未适配。实现及最新主机验证见 `REMEDIATION_0.7.3.md`，历史发行验证继续归属各版本。

rc4 的 `RawInputDiscovery` 共用于左右键和拍照键滑动；sysfs 无唯一匹配时读取内核 proc 输入注册表，精确匹配唯一名称及唯一 event handler。sysfs 多匹配继续拒绝，读取失败提供限频日志。`ShortcutMethodMatcher` 在既有 owner 中按精确签名匹配唯一方法。版本卡片监听 Xposed 连接代次及页面生命周期，展示 API 能力和查询原因。

- 旧侧键：`SideKeyController` 在一次单/双击或摩斯手势期间使用同一设置快照，`LegacySideSettingsPolicy` 校验最新设置，变化或不可读时取消。
- 四键实验桥：`PhysicalKeyConfigurationPolicy` 由有效单键动作和双键成员计算需求；主开关/四键关闭或空绑定时需求为空，有需求保留 policy-relay 电源观察，并按需增加 gpio-keys / cs_press。`MultiKeyRawReaders` 无需求时 IDLE，按需发现并打开节点；按住期间撤销需求时取消动作、DRAINING 并保持释放配对后关闭。`RawKeyDemandSession` 保留排空期间的按压归属。`MultiKeyPolicyBridge`、`PhysicalInputRuntime` 和 `PhysicalChordCoordinator` 识别及仲裁；stream 失败/中断使桥停止，generation 失效并停止 runtime。设备行为与恢复待核验。
- 音量：policy hook 经 `VolumeBridgeRoutePolicy` 选择 legacy 或 multi-key；首次按下确定归属，保持到全部释放。配置变化取消动作并等待释放，等待期间新按下只做校验。禁用状态下被动收到的非法事件已避免永久停止桥；已归属按压仍严格校验。历史记录中 2 个音量路由回归已通过，code18 主机单测汇总见当前验收，设备行为待核验。
- 拍照键滑动：`CameraSlideActionBridge` / `RawCameraSlideObserver` 是默认关闭的候选非消费观察路径；包含亮屏、锁屏、电源、设置和去重检查。变焦计划被明确阻止，可信预览和 touch 监视来源待接入；`CameraZoomSessionRunner` 尚无生产输入 hook 调用。
- 动作：`ActionExecutor` 使用固定 `ActionDispatchRoute` 标识分派来源，窗口走任务快照守卫，Shell 走专用执行链。原厂事件与自定义动作并发的设备语义需验证。

## 窗口与 UI 增量

`TaskWindowRequestMethod.Prepared` 准备单次反射调用并区分 SENT / ACCEPTED / REJECTED。普通及自定义 bounds 小窗使用厂商入口；恢复全屏改用 API 31+ WCT 设置 mode=1、空 bounds、解除隐藏及前置，后台收起用 setHidden 与 reorder；MINI 仍使用事件 2002。任务快照与交换含 API 29 守卫，自定义 bounds 限定 PLG110 / SDK 36。调用 false/异常后仍按目标 taskId 观察结果，最多 21 次、间隔 100 ms；日志分离派发回执与后置状态。

交换处理第一步隐藏原小窗的情况，使用稳定容器 token 复核身份；第二步明确拒绝且两任务身份、模式和可见性符合补偿条件时允许一次补偿，复核区分 VERIFIED / ROLLED_BACK / PARTIAL。后台收起前保存精确 token 的进程内意图记录，延迟生效或异常时保留恢复机会。源码修正及结果枚举的存在分别记录；窗口效果、恢复误触录音根因及边缘收起语义待设备核验。

`WindowActionEditor` 保留自定义大小/位置下拉状态。`MultiKeySettingsPolicy` 同时用于桥兼容判断和配置冲突提示。`MainActivity` 通过公开 `Window.Callback` 观察应用窗口按键并继续原派发；中英资源与诊断取词已调整。

导航采用首页、四键、工具、设置四页。首页集中系统加载版本、桥状态、重启提示和 `KeyLabDiagnosticPanel` 连续测试；第二页集中主开关、绑定计数、同步反馈、方案及单键/上下滑/组合配置。`KeyModeScreen` 是唯一方案切换入口。0.7.3 中，当前旧方案下左键 `PHYSICAL_LEFT` 直达 `LegacySideScreen`，其他单键直接进入单击/双击/长按编辑，未启用时显示草稿提示。详情方案卡、音量跳转混合页与 `BindingEditor` 重复能力说明已移除；legacy 组合从 `Other` 独立到“组合键配置”页。工具页提供反馈、执行设置、诊断与备份；输入设备路径和旧键码归入方案页。既有配置保留，settings/runtime 算法保持原有实现。

自由双键在四键中选两颗不同键，映射既有六个无序槽位，允许组合共享成员。`PhysicalChordEditPolicy` 以编辑基线校验同键、占用、过期、空新绑定和有效路线的旧方案冲突，移动时在同次设置更新中清空原槽。草稿显式保存，当前休眠绑定保留至对应方案启用。

`ZeroKeySettings` 在初次读取、服务绑定后重读、保存和导入时调用 `MultiKeySettingsPolicy.normalize`。开启四键会迁移空左键槽位的旧绑定及有效振动设置，保留已有新绑定；非默认旧键码存在旧动作或组合时保留配置并关闭四键。单键按上述入口直接编辑并提示未启用草稿，自由双键编辑器支持休眠草稿；独立旧音量快捷启用时，两个音量键和音量加减组合仍可编辑。旧音量快捷与旧动作、摩斯、组合、光标或四键冲突时自动关闭，运行时校验继续保留。备份确认页会提示归一化影响。

业务详情的输入框、滑块、开关和动作选择器使用 NEW-UI kit 组件，提示卡片使用主题语义色。raw 输入由 `InputEventTime.toUptimeMillis` 转换新鲜 uptime/realtime 时间，再由 `acceptOrderedMillis` 按转换后的 uptime 毫秒高水位检查顺序：允许最多 1 ms 回退，高水位取前值与新值的最大值，超界或非法值失败。左右 raw 键及滑动观察共用该校验，应对 realtime 回拨及采样偏差；500 ms 新鲜度、未来时间、溢出及歧义校验继续保留。已发布的 rc2 附件保持发布时内容。

中文资源声明 `tools:locale`，应用 `resourceConfigurations` 限定 en/zh，供 lint 正确建立语言模型；较新的 `localeFilters` 单独使用仍无法过滤 lint。无效旧语言值回退为跟随系统。

## 连续测试会话

`DiagnosticSessionController` 使用应用级 scope，页间切换继续采集，私有 `DiagnosticSessionStore` 持久化版本化二进制检查点；进程恢复将录制会话标为 INTERRUPTED，继续录制时标注缺口和 uptime 分段。INPUT 要求主开关关闭，ACTION 要求开启，电源仅支持输入观察。会话记录项目、尝试、备注、配置、用户结果和多来源接收证据；选择预期动作保持记录用途，动作执行仍依赖既有绑定及实体输入。

采样周期 1 秒，记录应用窗口、系统 relay、logcat、raw-key、raw-axis、框架连接。单会话估算 2 MiB、100 次尝试、证据阈值 12000 条，文件 4 MiB、总预算 16 MiB；容量和存储错误留痕。结束后以 SAF 导出所有已存会话的 UTF-8 文本。检查点恢复与采集器连续性分别验收，后台存活、权限和 SAF 行为待核验。

备注命令与采样、结果和落盘共用 Mutex 串行化，UI 为当前尝试保留即时草稿，检查点防抖 500 ms。SAF 输出流成功关闭后，Store 为已终止且恢复诊断开关完成的归档保存 SHA-256 内容指纹凭证。用户确认清理时重新比对文件指纹，仅清理已导出且保持原内容的归档；内容修改撤销凭证，清理后重新加载剩余归档。凭证保存在应用进程内存，进程重启需重新导出。

## 当前验收

0.7.3 / code19：27 类、260 个单测通过；Release 组装成功；Release lint 为 0 errors、261 warnings、6 hints。版本、固定签名、源码 ZIP 及 8 个附件检查通过。真机 UI、实际输入与原厂兼容性待核验，详见 `RELEASE_0.7.3.md`。

## 历史验收（0.7.2）

`0.7.2` / code18：32 个独立 Java 入口通过；`:app:testDebugUnitTest` 通过 27 类、260 tests，failures / errors / skipped 均为 0；`:app:assembleRelease` 成功；`:app:lintRelease` 为 0 errors、253 warnings、6 hints。终端 `term_1796556738983_42` 退出 0，`BUILD SUCCESSFUL`，耗时 5 分 44 秒，日志 `/tmp/terminal_term_1796556738983_42.log`。Debug lint 本轮未运行，Debug 组装本轮无独立执行结果记录。APK 元数据、固定签名、APK 摘要及本次打包快照附件检查通过，日志 `/tmp/terminal_term_1796557556085_43.log`；最终文档需重新归档，发布状态为待发布，设备效果待核验，详见 `RELEASE_0.7.2.md`。源码附件采用完整工作区 ZIP，发行标签及自动源码归档对应历史提交基线。

## 历史验收（rc1）

2026-12-05：`:app:testDebugUnitTest` 通过 17 个测试类、164 个用例，失败/错误/跳过均为 0；独立 Java 31 个入口通过（临时免清理 runner，相同生产及测试源码）。`:app:lintDebug` 为 0 errors、226 warnings、4 hints；`:app:assembleRelease` 与 `lintVitalRelease` 通过临时 init 以 unsigned 方式成功。完整构建日志 `/tmp/opencode/keylab-android/rc1-final-build.log`，终端 `term_1796504734262_14` 退出 0，耗时 9 分 46 秒。

完整 Release lint（2026-12-05）：`:app:lintRelease` 成功，`lint-results-release.txt` 为 0 errors、220 warnings、4 hints；终端 `term_1796505370634_15` 退出 0，耗时 3 分 51 秒，日志 `/tmp/opencode/keylab-android/rc1-lint-release.log`。候选目录内 APK 元数据及签名检查已完成：`aapt` 确认包名 `com.arena.sidekeylab`、版本 `0.7.2-rc1` / 14、minSdk 26、targetSdk 35、compileSdk 37、语言 default/en/zh，签名检查符合 unsigned 预期。

公开预发行已发布于 https://github.com/yz8023/KeyLab/releases/tag/v0.7.2-rc1 。当前工作区包含发布后的修改，最新主机验证与附件边界见 `DEVELOPER_GUIDE.md`。目标设备与原签名材料待提供；安装需要签名，覆盖旧安装需要原签名证书。历史设备事实及 0.7.1 签名 hash 保留于 `项目接手说明.md`。
