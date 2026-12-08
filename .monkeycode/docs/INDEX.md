# KeyLab 文档索引

当前版本：**0.7.4，code 20**。KeyLab 是 Android Xposed/LSPosed 主模块，用于侧键、音量、组合手势与动作配置；设置界面采用 Compose 与 ZeroUI，诊断集成在主应用内。本轮交付首批动作结果、手电状态和隐藏任务生命周期整改，验证及剩余范围见 `RELEASE_0.7.4.md`。0.7.3 的历史 UI 与交付记录保留在下文。

## 阅读导航

| 文档 | 内容 |
| --- | --- |
| `.monkeycode/docs/ARCHITECTURE.md` | 进程边界、模块、输入与动作流 |
| `.monkeycode/docs/INTERFACES.md` | 配置、输入桥、窗口与诊断契约 |
| `.monkeycode/docs/DEVELOPER_GUIDE.md` | 环境、检查入口与交付边界 |
| `.monkeycode/docs/RELEASE_0.7.3.md` | 0.7.3/code19 UI 修正、交付验证与设备验收 |
| `.monkeycode/docs/RELEASE_0.7.4.md` | 0.7.4/code20 首批整改与累计源码提交 |
| `.monkeycode/docs/REMEDIATION_0.7.3.md` | 交接整改首批动作结果、手电状态、隐藏任务生命周期及剩余项 |
| `.monkeycode/docs/RELEASE_0.7.2.md` | 0.7.2/code18 历史源码说明、系统加载要求与验证记录 |
| `.monkeycode/docs/RELEASE_0.7.2_RC2.md` | rc2 中文发布说明与验证记录 |
| `.monkeycode/docs/RELEASE_0.7.2_RC3.md` | rc3 配置冲突修复与 NEW-UI 详情更新 |
| `.monkeycode/docs/RELEASE_0.7.2_RC4.md` | rc4 输入来源发现、系统版本查询及快捷指令适配 |
| `.monkeycode/docs/RELEASE_SIGNING.md` | 固定签名、公开证书和备份流程 |
| `项目接手说明.md` | 历史设备事实、0.7.1 签名记录、待办与验收 |
| `实验版本说明.md` | 本轮变化与实验限制 |
| `.monkeycode/specs/2026-12-05-keylab-completion/requirements.md` | 累积需求、历史状态及本轮验收条件 |
| `.monkeycode/specs/2026-12-05-keylab-completion/design.md` | 累积设计与本轮接口、错误处理及验证设计 |
| `.monkeycode/specs/2026-12-05-keylab-completion/tasklist.md` | 本轮源码对照完成项与待核验任务 |

路径均相对仓库根目录；历史现场事实以接手说明为准。

## 本轮变化

- 旧方案下左键 `PHYSICAL_LEFT` 直达 `LegacySideScreen`；其他单键直接编辑单击/双击/长按，未启用时显示草稿提示。
- 移除详情方案卡、音量跳转混合页及 `BindingEditor` 重复能力说明；legacy 组合从 `Other` 独立到“组合键配置”页。
- 保留既有配置，settings/runtime 算法保持原有实现，详见 `RELEASE_0.7.3.md`。

## 0.7.2 变化（历史记录）

- 按有效单键动作及双键成员启用四键来源；空绑定需求为空，有需求保留 policy-relay 电源观察，左右 raw 按需 IDLE/READY/DRAINING。上下滑使用独立观察路径。
- 系统运行状态协议 v2 增加 requiredSources，首页按需显示缺失来源。模块更新后完整重启设备加载并核对系统版本；应用当前没有内置热重启执行入口。
- 自由双键沿用六个无序槽位，显式保存草稿并校验占用、基线过期及生效路线冲突。首页集中状态与连续测试，第二页集中配置。
- 应用级连续测试会话保存尝试、备注、用户结果、配置和多来源证据，私有检查点恢复标记中断；结束后通过 SAF 导出全部已存会话文本。
- 输入顺序按转换后 uptime 高水位检查，最多容许 1 ms 回退，超界仍失败。诊断备注串行更新并提供即时草稿；SAF 成功后生成进程内指纹凭证，确认后清理已导出且内容保持原样的终止归档，进程重启需重新导出。
- 窗口回执与结果观察分离，恢复/隐藏使用精确容器 WCT，交换处理第一步隐藏及有条件的一次补偿；设备效果及边缘语义待核验。

## 既有增量（历史记录）

- stream 失败停止并取消待执行动作；legacy 手势设置快照和新鲜度检查；音量路由归属保持到全释放。禁用状态下被动收到的非法音量事件已避免永久停止桥，已归属按压仍严格校验。
- 小窗厂商方法按请求分支解析，任务信息路径增加 API 29 守卫。
- 自定义大小/位置下拉状态、配置冲突 UI、中英资源、公开 `Window.Callback` 诊断入口。中文资源声明 `tools:locale`，应用 `resourceConfigurations` 限定 en/zh 以供 lint 建立语言模型；较新的 `localeFilters` 单独使用仍无法过滤 lint。无效旧语言值回退为跟随系统。
- 发布后增量：NEW-UI 四页布局、旧绑定及振动迁移、raw 时钟转换、电源取消和释放、首页实时桥查询、隐藏任务恢复及交换补偿。逐项状态见 `.monkeycode/specs/2026-12-05-keylab-completion/requirements.md`。

## 验收边界

0.7.3 / code19：27 类、260 个单测通过，失败、错误及跳过均为 0；Release 组装成功；Release lint 为 0 errors、261 warnings、6 hints。`package-073.py` 已通过版本、固定签名、源码归档及 8 附件核验。发行地址及 APK 摘要见 `RELEASE_0.7.3.md`。真机交互及实体按键效果待核验，源码保持未提交状态。

## 历史验收（0.7.2）

0.7.2 / code18：32 个独立 Java 入口通过；`:app:testDebugUnitTest` 通过 27 类、260 tests，failures / errors / skipped 均为 0；`:app:assembleRelease` 成功；`:app:lintRelease` 为 0 errors、253 warnings、6 hints。终端 `term_1796556738983_42` 退出 0，`BUILD SUCCESSFUL`，耗时 5 分 44 秒，日志 `/tmp/terminal_term_1796556738983_42.log`。Debug lint 本轮未运行，Debug 组装本轮无独立执行结果记录。`package-072.py` 已成功，日志 `/tmp/terminal_term_1796557556085_43.log`；APK 元数据、固定证书 v2 单 signer 签名、APK 摘要及本次打包快照的 348 个源码文件逐文件 hash/CRC、8 附件检查通过，候选目录 `app/build/outputs/candidate/0.7.2`。最终文档需重新归档，设备行为待核验。预定发布链接 https://github.com/yz8023/KeyLab/releases/tag/v0.7.2 ，状态为待发布。历史结果保持所属版本，详细验收任务见 `RELEASE_0.7.2.md` 及 spec 的 `tasklist.md`。

实际交付源码以完整工作区 ZIP 为准；发行标签及 GitHub 自动源码归档对应历史提交基线。完整工作区 ZIP 的内容与摘要核验结果待补充。

## 历史验收（rc1）

2026-12-05：`:app:testDebugUnitTest` 通过 17 个测试类、164 个用例，失败/错误/跳过均为 0（含 2 个新增音量路由回归）；独立 Java 31 个入口通过（临时免清理 runner，相同生产及测试源码）。`:app:lintDebug` 为 0 errors、226 warnings、4 hints；`:app:assembleRelease` 与 `lintVitalRelease` 通过临时 init 以 unsigned 方式成功。完整构建日志 `/tmp/opencode/keylab-android/rc1-final-build.log`，终端 `term_1796504734262_14` 退出 0，耗时 9 分 46 秒。

完整 Release lint（2026-12-05）：`:app:lintRelease` 成功，`lint-results-release.txt` 为 0 errors、220 warnings、4 hints；终端 `term_1796505370634_15` 退出 0，耗时 3 分 51 秒，日志 `/tmp/opencode/keylab-android/rc1-lint-release.log`。候选目录内 APK 元数据及签名检查已完成：`aapt` 确认包名 `com.arena.sidekeylab`、版本 `0.7.2-rc1` / 14、minSdk 26、targetSdk 35、compileSdk 37、语言 default/en/zh，签名检查符合 unsigned 预期。

公开预发行已发布于 https://github.com/yz8023/KeyLab/releases/tag/v0.7.2-rc1 。当前工作区包含发布后的修改；最新主机检查、发布附件与标签差异见 `DEVELOPER_GUIDE.md`。目标设备与原签名材料待提供；安装需要签名，覆盖旧安装需要原签名证书。

待完成：可信相机预览与 touch 监视来源、原厂/第三方变焦、恢复误触录音根因、真机边缘及紧急组合语义、设备验收与原签名交付。0.7.1 签名与 APK hash 对应历史版本。
