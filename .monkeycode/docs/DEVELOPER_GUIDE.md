# KeyLab 开发与验收指南

当前版本：`0.7.4`（code 20）。首批整改与发布验证见 `RELEASE_0.7.4.md`，固定签名及备份流程见 `RELEASE_SIGNING.md`。代码入口、接口分别见同目录 `ARCHITECTURE.md` 与 `INTERFACES.md`；0.7.3 及更早结果保留为历史记录，历史设备事实及签名记录见根目录 `项目接手说明.md`。

## 环境

- JDK 21、Gradle wrapper 9.3.1、Android SDK API 37；主应用 minSdk 26、targetSdk 35。
- 模块 `:app` 与 `:kit`，依赖源见 `settings.gradle.kts`；构建需要相应依赖缓存或仓库访问。
- 历史会话 SDK/JDK 构建环境位于 `/tmp/opencode/keylab-android`。rc2 使用正常 Release 签名配置；`run-signed-gradle.sh` 提供单 worker 受限构建参数。历史 unsigned init 用于此前验证；0.7.2 主机构建结果见历史验证状态。
- 历史记录中目标设备缺席，本轮设备连接待核验。用户已授权生成固定新签名，私钥库与配置按既有流程保存在工作区受忽略的 `keystore/` 目录，跨工作区需私下备份和恢复；0.7.2 APK 已核验为固定证书签名，结果见历史验证状态。

## 检查入口

以下命令在仓库根目录执行，环境构建需使用 JDK 21、Android SDK 及已初始化的固定签名配置：

```bash
# Android 单元测试、完整 debug/release lint、release 组装
./gradlew :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:assembleRelease

# 独立 Java 回归入口
bash tests/run-pure-tests.sh
```

`tests/run-pure-tests.sh` 通过 `javac` 编译 Java 源码并逐个运行 32 个测试入口；Kotlin/Android 检查走 Gradle。Java 入口数量与 Android JUnit 用例数采用不同计量方式。构建与 Java 命令需通过平台受管理后台终端执行，启动前检查已有任务，按需限制资源。

2026-12-05 的独立 Java 验证使用临时免清理 runner，采用相同生产及测试源码，31 个入口全部通过；该结果记录的是此次临时 runner 的执行。

此前约 2 GB 环境发生过 Kotlin/D8 并行 OOM，可按接手说明采用单 worker 和分段构建。已完成构建的完整日志为 `/tmp/opencode/keylab-android/rc1-final-build.log`。

## 本轮验证状态

0.7.4 首批整改：29 类、274 个 JUnit 用例和 32 个独立 Java 入口通过；Release 组装成功，Release lint 为 0 errors、263 warnings、6 hints。版本递增后的日志见 `RELEASE_0.7.4.md`，变更范围和剩余项见 `REMEDIATION_0.7.3.md`。以下 0.7.3 交付结果保留原发行归属。

0.7.3 / code19：27 类、260 个单测通过，失败、错误及跳过均为 0；Release 组装成功；Release lint 为 0 errors、261 warnings、6 hints。APK 元数据、固定签名、摘要与 8 个附件检查通过，真机交互及实体按键效果待核验。源码保持未提交状态，发行地址见 `RELEASE_0.7.3.md`。

`/tmp/opencode/keylab-android/package-073.py` 参考 `package-072.py`，替换版本与 code，保留测试、lint、固定签名及附件校验逻辑；目标目录为 `app/build/outputs/candidate/0.7.3`。脚本已通过，文档变更后重新执行以生成最终归档和摘要。

UI 待核验项：旧方案左键 `PHYSICAL_LEFT` 直达 `LegacySideScreen`；其他单键直接编辑单击/双击/长按并提示未启用草稿；详情方案卡、音量跳转混合页及 `BindingEditor` 重复能力说明移除；legacy 组合从 `Other` 独立到“组合键配置”页。核对页面往返后既有配置保持。

## 历史验证状态（0.7.2）

0.7.2 / code18 的最终主机验证：终端 `term_1796556738983_42` 已退出，退出码 0；日志 `/tmp/terminal_term_1796556738983_42.log` 记录 `BUILD SUCCESSFUL`，耗时 5 分 44 秒。

| 检查项 | 实际结果 |
| --- | --- |
| 独立 Java | 32 个入口通过 |
| `:app:testDebugUnitTest` | 27 类、260 tests；failures / errors / skipped 均为 0 |
| `:app:assembleRelease` | 成功 |
| `:app:lintRelease` | 0 errors、253 warnings、6 hints |
| `:app:lintDebug` | 本轮未运行，历史结果保持原版本归属 |
| `:app:assembleDebug` | 本轮无独立执行结果记录 |
| APK 版本/签名/摘要 | 已核验：0.7.2 / 18、`com.arena.sidekeylab`，v2 有效、单 signer、固定证书一致 |
| 源码及发布附件 | 本次打包快照的 348 个源码文件逐文件 hash 与 CRC 校验、8 附件检查通过；最终归档需包含更新后的文档 |
| GitHub 发布 | 待发布，预定链接 https://github.com/yz8023/KeyLab/releases/tag/v0.7.2 |
| 设备功能及原厂兼容性 | 待设备核验 |

`package-072.py` 成功，日志 `/tmp/terminal_term_1796557556085_43.log`，候选目录 `app/build/outputs/candidate/0.7.2`。固定证书 SHA-256：`dad606176a5b9ad9ca152c8d364187ff48fbe26ac91ba11752e0e28389c5b855`；APK SHA-256：`40f726ff9fdfd4b553345ad7b50cbee684ec4ad6f3c6796367dee5ea9fd7d0d2`。

## 0.7.2 验收流程（待核验）

1. 安装更新后完整重启设备，确认 LSPosed 范围与首页 system_server 加载版本。协议 v2 与旧系统代码不匹配可能导致查询超时；应用当前没有内置热重启执行入口，首页刷新仅查询状态。
2. 第二页配置主开关、方案及动作，分别记录本地保存、远程同步和首页系统快照。验证空绑定需求为空、仅左/仅右/纯音量/组合成员的 requiredSources，以及滑动独立路径；确认无需求来源显示“当前配置无需使用”。
3. 按住 raw 键时移除绑定，核对动作取消、DRAINING、释放配对和 IDLE；排空中恢复绑定后完成原释放。补验来源不可读、stream 丢失、STOPPED 首因和重启后的加载，采集节点权限及实际事件证据。
4. 自由双键验证六个无序槽、反向同槽、成员共享、占用/过期/同键/新建空动作/旧路线冲突、移动时清原槽及保存失败重试。旧方案休眠草稿和独立旧音量双键分别确认。
5. 首页 INPUT 会话在主开关关闭时开始，ACTION 在开启时开始，电源限定输入模式。手动触发已保存绑定，记录备注及完成/失败、重测和下一项；切换页面继续采样，结束后 SAF 导出所有已存会话。复核取消导出、写入失败、进程中断恢复、继续缺口、容量、诊断开关恢复及主开关变化中断。
6. 窗口逐项采集 window_stage 日志及同一 taskId/token 的模式/可见性：普通/自定义进入、WCT 恢复、后台收起及恢复、MINI、交换第一步隐藏、false/异常后观察、第二步拒绝及补偿。按 REQUESTED / UNKNOWN / REJECTED / VERIFIED / ROLLED_BACK / PARTIAL 等保留真实结果，MINI 边缘形态和录音误触根因单独确认。
7. 验证转换后 uptime 高水位：最多 1 ms 回退维持高水位，超过容差、非法值及新鲜度/未来/溢出/歧义输入仍失败；覆盖 realtime 回拨后的转换序列。核验左右 raw 与滑动路径使用同一规则。
8. 连续输入备注时验证即时草稿与最终归档内容，覆盖采样、结果及切换项目的串行更新。SAF 成功后确认清理已导出归档；验证修改归档使凭证失效、录制/恢复待处理时保护归档、取消确认、输出关闭失败，以及进程重启后需重新导出。

持续记录依赖应用进程及采集权限；进程恢复保留检查点和中断标记。SAF 文本包含配置与可能的命令/URL，分享前检查。导出流成功关闭后仅为已终止且诊断恢复完成的归档生成进程内 SHA-256 凭证，确认清理时复核内容指纹；进程重启需重新导出。上述设备验收结果待核验。

## 0.7.2 源码交付

源码附件采用完整工作区 ZIP，包含版本对应的源码、测试、配置、文档及相关脚本；私钥、口令和私有资料按签名规则排除。发行标签指向历史提交基线，GitHub 自动源码归档对应该历史基线。复现、审查及交付核对应使用完整工作区 ZIP 与最终摘要清单。本次打包快照的源码逐文件 hash、CRC 及 8 附件检查已通过；文档更新后需重新归档并更新最终校验清单，源码 ZIP 摘要由最终归档确定。

## 历史验证（rc4 及更早）

rc4 最终主机验证（2026-12-06）：`:app:testDebugUnitTest :app:assembleRelease :app:lintRelease` 成功，19 类 202 用例通过。最终日志 `/tmp/terminal_term_1796549896564_37.log`，退出 0，耗时 4 分 24 秒。Release 使用固定项目签名，交付目录 `app/build/outputs/candidate/0.7.2-rc4/`；设备实际输入和快捷指令适配效果待安装确认。

rc3 发布构建（2026-12-06）：`:app:testDebugUnitTest :app:assembleRelease :app:lintRelease` 全部成功，17 类 178 用例通过，完整 Release lint 为 0 errors、246 warnings、5 hints。日志 `/tmp/terminal_term_1796530250915_33.log`，退出 0，耗时 5 分 57 秒。采用固定项目 Release 签名，候选目录 `app/build/outputs/candidate/0.7.2-rc3/`。标签仍指向已有仓库基线，本轮源码随附件 ZIP 交付。

rc2 发布验证（2026-12-06）：`:app:testDebugUnitTest :app:assembleRelease :app:lintRelease` 全部成功，17 个测试类、168 个用例通过，完整 Release lint 为 0 errors、228 warnings、5 hints。APK v2 签名通过核验，证书与固定公开证书一致，版本为 `0.7.2-rc2` / 15。日志 `/tmp/terminal_term_1796519242652_25.log`，退出 0，耗时 6 分 49 秒。发布候选目录为 `app/build/outputs/candidate/0.7.2-rc2/`，附件及当前验收边界见 `RELEASE_0.7.2_RC2.md`。

2026-12-06 配置入口合并与 NEW-UI 详情更新：统一方案切换、配置加载/保存/导入归一化，保留独立旧音量方案的绑定编辑。最终 17 个测试类、178 个用例通过，失败/错误/跳过均为 0；Debug 组装与完整 lint 成功，0 errors、246 warnings、5 hints。日志 `/tmp/terminal_term_1796529742035_32.log`，构建成功，耗时 3 分 40 秒；随后 apksigner 确认 APK v2 签名有效，证书为 Android Debug。新增警告包含移除重复控件后的未使用资源；设备列表仍为空。本轮属于工作区增量，已公开 rc2 附件保持发布时版本。

最终 Debug 产物：`app/build/outputs/apk/debug/app-debug.apk`，版本仍为 `0.7.2-rc2` / 15，SHA-256 为 `c24d2163b1f72641333f371ccbb53377503b44b518d24cfaa0cfe2618e5be076`。该包供本轮验证使用；正式交付应重新构建使用固定项目证书的 Release，Android Debug 证书与已发布 rc2 证书不同。

此前 2026-12-06 增量验证：

| 项目 | 结果 |
| --- | --- |
| Android 单测 | 17 个测试类、168 个用例，失败/错误/跳过均为 0，含迁移键码和有效振动回归 |
| 独立 Java | 32 个入口通过，日志 `/tmp/terminal_term_1796517872418_22.log` 前 33 行 |
| Debug 组装与 lint | `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` 成功，0 errors、234 warnings、5 hints |
| 最终检查日志 | `/tmp/terminal_term_1796518514854_24.log`，终端退出 0，耗时 3 分 15 秒 |
| 最新构建产物 | `app/build/outputs/apk/debug/app-debug-unsigned.apk`，临时 init 禁用签名；设备功能及原签名安装升级验收待完成 |

本轮修复包含应用与系统状态接收器注册标志、中文布局资源 locale 元数据、旧动作全局/局部振动迁移、raw reader 退出来源状态及内部错误原因。以下 2026-12-05 的 Release/lint 结果保留为历史记录；最新增量验证范围为 Debug。

| 项目 | 当前记录 |
| --- | --- |
| Android 单测（2026-12-05） | `:app:testDebugUnitTest`：17 个测试类、164 个用例，失败/错误/跳过均为 0，包含 2 个新增音量路由回归 |
| 纯 Java（2026-12-05） | 临时免清理 runner 使用相同生产及测试源码，31 个入口全部通过 |
| Debug lint（2026-12-05） | `:app:lintDebug`：0 errors、226 warnings、4 hints |
| Release 构建（2026-12-05） | `:app:assembleRelease` 与 `lintVitalRelease` 通过临时 init 以 unsigned 方式成功；`term_1796504734262_14` 退出 0，耗时 9 分 46 秒 |
| 完整 Release lint（2026-12-05） | `:app:lintRelease` 成功；`lint-results-release.txt`：0 errors、220 warnings、4 hints；`term_1796505370634_15` 退出 0，耗时 3 分 51 秒 |
| 设备与原厂兼容性 | `adb` 设备列表为空，待验收 |
| 签名与发布 | 公开预发行已发布；原签名可安装升级交付待完成 |

完整构建日志为 `/tmp/opencode/keylab-android/rc1-final-build.log`，完整 Release lint 日志为 `/tmp/opencode/keylab-android/rc1-lint-release.log`。`lintDebug`、`lintVitalRelease`、`lintRelease` 各自对应不同任务，以上均已有成功结果。unsigned APK 的组装结果与签名交付分别验收。

禁用状态下被动收到的非法音量事件已避免永久停止桥；已归属按压仍严格校验。中文资源声明 `tools:locale`，应用 `resourceConfigurations` 限定 en/zh，供 lint 正确建立语言模型；较新的 `localeFilters` 单独使用仍无法过滤 lint。无效旧语言值回退为跟随系统。

## 变更后的回归重点

1. 输入 stream 中断/EOF、待执行动作取消、启动时按住、乱序/重复/丢失、电源介入及进程停止；检查原厂及紧急组合语义。
2. legacy 设置在单/双击、长按、摩斯期间切换；音量重叠按键期间切换配置，检查归属保持与全释放后的重新选择。
3. 小窗分支方法缺失、API 26–28 守卫、恢复误触录音根因、真机边缘收起与交换部分成功/回滚。
4. 自定义大小/位置下拉、配置冲突 UI、中英资源及公开 `Window.Callback` 的派发行为；核验首页实时桥查询的状态、来源、停止原因及超时显示。
5. 可信相机预览与 touch 监视来源、原厂/第三方变焦，以及触屏、切后台、锁屏、旋转时的取消和目标一致性。

## 签名与资料

rc2 的固定 Release 签名配置及公开证书指纹见 `RELEASE_SIGNING.md`，变量接口定义见 `app/build.gradle.kts`。后续版本复用同一私钥库。历史旧签名安装需要备份并安排迁移。签名材料、凭据、用户原始诊断和私人厂商资料由所有者通过安全渠道保管及转交。0.7.1 code 13 的 APK/证书 hash 属于历史产物，继续保留在接手说明。

公开预发行：https://github.com/yz8023/KeyLab/releases/tag/v0.7.2-rc1 。附件包含源码 ZIP、unsigned APK 和 `SHA256SUMS-release.txt`。该 APK 需要签名后安装，覆盖旧安装需要原签名证书。标签对应已有基线，发布时工作区源码包含在附件 ZIP；GitHub 自动源码包对应标签基线。

本地旧候选包目录为 `app/build/outputs/candidate/0.7.2-rc1/`。本轮后续输入、窗口、运行状态和布局修改在该次发布之后，需重新构建和签名交付。设备功能验收持续待完成。

候选目录文件：

- `keylab-0.7.2-rc1-unsigned.apk`
- `keylab-0.7.2-rc1-source.tar.gz`
- `SHA256SUMS`
- `CANDIDATE_NOTES.md`
- `APK_METADATA.txt`
- `APK_PERMISSIONS.txt`
- `APK_SIGNATURE.txt`

候选目录内 APK 元数据及签名检查已完成：`aapt` 确认 package `com.arena.sidekeylab`、versionCode 14、versionName `0.7.2-rc1`、minSdk 26、targetSdk 35、compileSdk 37，语言 default/en/zh。`apksigner` 结果为 `DOES NOT VERIFY`、`ERROR: Missing META-INF/MANIFEST.MF`，符合 unsigned 预期。该 unsigned APK 的 SHA-256 为 `7916d0179aa602c43fd9c2f264ecc8c27b9b28753053318a8216df64560050ed`。

源码归档在文档定稿后生成，随后核验归档内容及最终 `SHA256SUMS`；上述 APK 核验结果与归档交付检查分别记录。
