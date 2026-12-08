# KeyLab 可用性修复与布局重做

Feature Name: keylab-completion
Updated: 2026-12-06

## 既有设计（正式版增量前）

- 沿用现有四键识别、生产动作执行与 ZeroUI 主题，不替换持久化枚举和绑定数据。
- `MultiKeySettingsPolicy.enable` 为启用入口提供一次设置迁移，现有新绑定优先，旧媒体组合迁移为对应 chord。
- `MultiKeySettingsPolicy.normalize` 统一加载、服务重读、保存和导入，关闭与当前方案冲突的旧音量路线；自定义旧键码存在旧动作或组合时关闭四键并保留原配置。归一化保持幂等。
- `InputEventTime` 将 evdev uptime/realtime 转换至 uptime，以毫秒精度校验新鲜度、溢出与歧义，输入流保留顺序和配对校验。
- `BridgeRuntimeStatus` 记录系统进程内桥及来源状态；应用通过签名权限保护的请求/回复读取，随机 nonce 和 5 秒超时控制状态有效性。状态查询仅提供信息。
- 电源配对有效时将取消/释放状态传递给识别器，完整保留物理键释放处理。非法配对与丢失输入仍停止桥。
- 窗口交换补偿采用原目标身份和模式双重复查；后台恢复记录任务 token、用户、显示器和组件，派发时核验本次设置快照。
- 主导航采用首页、四键、工具、设置；四键总览卡和手势选项卡复用 NEW-UI 的卡片及导航组件。
- `KeyModeScreen` 集中方案切换和旧输入设备参数；旧左键、旧组合和光标归入按键工作区，按当前方案显示编辑器。独立旧音量方案沿用同一音量键与双音量组合编辑器。详情控件采用 kit 主题组件；工具页提供执行、反馈、备份与诊断。

## 既有验证计划

纯 Java 回归覆盖时间转换、窗口交换补偿和隐藏任务身份。Android 单测覆盖旧绑定迁移与既有设置、输入路由。统一运行 Android 编译、单测与 lint。APK 签名和真机验收单独核对，使用检查结果描述交付状态。

## 历史待办（正式版增量前）

相机预览与触摸归属来源、连续滑动跨来源去重、设备窗口调用的实际结果和签名交付仍需要进一步实现或外部材料。完整验收以 requirements.md 的逐项结果为准。

## 0.7.2 / code18 当前设计补充

本节对应 R13–R25，前文保留为既有设计记录。正式数字版本由 `app/build.gradle.kts` 的 versionName=0.7.2、versionCode=18 定义。32 个独立 Java 入口、Android 27 类 260 tests、Release 组装及 Release lint 已完成，实际结果见验证设计与错误边界。

### 来源需求与运行状态（R13–R16）

`PhysicalKeyConfigurationPolicy.configuredKeys` 汇总单击/双击/长按非 NONE 动作及启用动作的双键成员，`requiredSources` 先校验主开关/四键开关，再生成电源 policy-relay 和按需左右 raw 来源。上下滑保持独立路径。`observes` 同时校验旧方案冲突；`MultiKeyRawReaders` 无需求时 IDLE，有需求才发现及打开节点。

`RawKeyDemandSession` 保存 held/forwarded/draining，取消需求时取消运行时动作并保留释放配对；排空中恢复需求保持本次归属。来源丢失或事件异常继续通过 bridge.fail 停止并保留首因。STOPPED 为当前 system_server 终态。

`BridgeRuntimeProtocol` VERSION=2，Snapshot 增加 requiredSources，SourceState 增加 IDLE/DRAINING，保留 signature 权限、nonce、严格字段及 5 秒超时。首页将无绑定、停用、冲突、设备限制、缺失来源和运行状态分开显示。协议升级需完整重启加载系统侧代码；应用当前没有内置热重启执行入口。配置落盘、远程同步、系统配置读取及模块版本证据分别展示。

### 配置与自由双键（R17–R18）

保持 `PhysicalChordBindings` 六个无序槽位及现有持久化格式，允许成员键共享。编辑器以 rememberSaveable 保留草稿/基线，`PhysicalChordEditPolicy.save` 检查 SAME_KEY、STALE、OCCUPIED、EMPTY_NEW_BINDING 及生效路线的 LEGACY_CONFLICT；通过后在同次设置更新中移动绑定。保存回读槽位后更新基线，远程同步警告继续独立显示。休眠草稿可保存，独立旧音量路线对双音量组合生效。

`KeyLabHomeScreen` 提供状态、重启提示及 `KeyLabDiagnosticPanel`；第二页提供主开关、绑定计数、同步提示、方案切换、单键/滑动和组合入口。其余工具与设置沿用现有导航。

### 持久连续会话（R19–R21）

模型包含 DiagnosticSession、DiagnosticAttempt、DiagnosticEvidence、DiagnosticItem。会话记录 mode、phase、配置、墙钟/uptime、attempt ID、用户结果和备注；证据使用接收时间、source/status、gapPossible 及 attemptId 关联。选择预期动作保持记录用途，实际动作仍由已保存绑定及物理输入执行。

`DiagnosticSessionController` 为应用级单例，Main scope + SupervisorJob，命令经 Mutex 串行化，存储走 IO；采样间隔 1 秒、备注检查点防抖 500 ms。页销毁保持会话，进程恢复将 RECORDING 标记 INTERRUPTED，继续录制保留缺口和独立 uptime 段。INPUT 要求关闭主开关，ACTION 要求开启且电源排除；采样时主开关失去前提则中断。

`DiagnosticSessionStore` 写入私有 diagnostic-sessions，版本化 MAGIC、字段长度及尾随内容校验，临时文件 fd.sync 后替换。单会话估算上限 2 MiB、100 次尝试、证据阈值 12000 条；编码文件上限 4 MiB，总预算 16 MiB，预留替换空间。达到容量进入 CAPACITY，存储/采集异常留警告，临时诊断开关的开启和恢复结果各记录本地/远程状态。后台存活和采集权限需设备验收。

结束录制后由 SAF CreateDocument(text/plain) 取得 URI，export 读取全部已存会话并输出 UTF-8 文本；回调时再次校验录制状态。取消选择保持会话，写入/读取失败显示错误。报告保留用户结果与接收证据范围、缺口及配置隐私提示。

### 时序高水位与归档生命周期（R23–R25）

`InputEventTime.acceptOrderedMillis(converted, lastHighWater)` 以 INVALID 初始化高水位，检查转换后的 uptime 毫秒：回退最多 1 ms 时返回 max(converted, lastHighWater)，超界或非法值返回 INVALID。左右 raw reader 与滑动 observer 共用此规则，应对 realtime 回拨及转换采样偏差。`toUptimeMillis` 的 500 ms 新鲜度、未来时间、溢出及歧义检查继续独立生效。

`note` 通过 command(showBusy=false) 取得同一 Mutex 后更新活动尝试，UI 维护按尝试身份的即时草稿，限制 2000 字符，检查点防抖 500 ms。采样、结果、备注及持久化采用相同串行命令边界。

SAF 输出流完整写入且关闭成功后调用 `markExported`，为终止且 restoreDiagnostic=false 的会话编码计算 SHA-256，按 session ID 保存进程内凭证。后续 save 发现内容变化时撤销凭证。用户在确认对话框确认后调用 `clearExported`，当前录制或恢复待处理时阻止清理，Store 复核文件指纹后仅清理匹配归档；Controller 取消备注检查点并在 finally 重读最新剩余归档及凭证数量。凭证随进程结束失效，重启后要求重新导出。写入/关闭失败保持该次无新增凭证，确认取消保持归档。

### 窗口请求与交换（R22）

`TaskWindowRequestMethod.Prepared` 封装反射方法、接收者、参数及 attempted 标记。调用一次后按 void/boolean/Boolean 映射 SENT/ACCEPTED/REJECTED，异常保留不确定性；准备失败在派发前结束。普通/自定义小窗仍用厂商入口；恢复采用 API 31+ WCT 设置 fullscreen、清 bounds、解除隐藏及前置，隐藏采用 setHidden+reorder，MINI 事件 2002 保留待核验语义。

`TaskWindowGuard` 以任务、用户、显示器、activityType 及 token 复核身份，token 缺失路径使用组件。false 或异常后保留目标，按 taskId 最多观察 21 次、间隔 100 ms；同一任务可见且达到目标模式才记 VERIFIED。`CurrentTaskWindowAction.Trace` 提供请求编号和 prepare/revalidate/dispatch/verify 等阶段及回执/异常证据。

`TaskWindowSwapGuard` 按非原子两步执行，观察第一步后兼容原小窗被隐藏的状态，稳定 token 允许对原容器恢复。每阶段先检查两任务是否已达最终目标；第二步明确拒绝且两任务身份/模式/可见性满足条件时补偿一次，复核区分 VERIFIED、ROLLED_BACK 和 PARTIAL。异常路径保留部分状态。

`HiddenTaskWindowGuard.pending` 在隐藏调用前记录精确容器意图，延迟效果和异常仍保留恢复机会；恢复检查隐藏状态、token 和身份，成功观察后清除。恢复记录位于系统进程内存，进程结束后失效。

### 验证设计与错误边界

最终主机验证：32 个独立 Java 入口通过；`:app:testDebugUnitTest` 通过 27 类、260 tests，failures / errors / skipped 均为 0；`:app:assembleRelease` 成功；`:app:lintRelease` 为 0 errors、253 warnings、6 hints。终端 `term_1796556738983_42` 退出 0，日志 `/tmp/terminal_term_1796556738983_42.log`，`BUILD SUCCESSFUL`，耗时 5 分 44 秒。Debug lint 本轮未运行，Debug 组装本轮无独立执行结果记录。设备侧继续覆盖 1 ms 高水位容差及超界失败、备注即时交互、SAF 导出/确认清理、窗口 false/异常后观察/交换隐藏/补偿和 token 身份。

设备验收覆盖完整重启加载、协议 v2、节点权限、原厂/电源共存、跨页采集及进程恢复、SAF 取消与失败、窗口模式及可见性、MINI 边缘形态和录音误触，实际设备效果继续待核验。rc1 至 rc4 的历史测试和签名结果保持原版本归属；0.7.2 Release 组装已成功，APK 元数据、固定签名、APK 摘要及本次打包快照附件检查通过，日志 `/tmp/terminal_term_1796557556085_43.log`。最终文档需重新归档，发布状态为待发布，详见 `RELEASE_0.7.2.md`。

源码交付采用完整工作区 ZIP，包含版本对应的源码、配置、测试、文档及相关脚本，并按签名规则排除私有材料。发行标签与 GitHub 自动源码归档保留历史提交基线归属，复现及审查使用实际交付 ZIP 与最终摘要。
