# KeyLab：0.7.4（code 20）

当前版本修复动作结果反馈、手电实际状态确认及隐藏任务记录失效处理，明确标识尚待适配的变焦草稿。包含此前按需输入来源、连续诊断、组合键和配置入口调整。发布说明见 `.monkeycode/docs/RELEASE_0.7.4.md`，逐项整改状态见 `.monkeycode/docs/REMEDIATION_0.7.3.md`。

下载：https://github.com/yz8023/KeyLab/releases/tag/v0.7.4 。版本使用固定 Release 证书；安装后完整重启设备并核对 system_server 加载版本。相机实际变焦后端、部分异步结果与厂商功能真机验收继续按整改清单推进。以下 rc2/rc1 内容为历史记录。

> **本轮变更**：NEW-UI 四页布局、旧绑定及有效振动迁移、raw 时钟与电源释放修复、首页实时桥状态、小窗后台恢复及交换补偿。完整变化见 `.monkeycode/docs/RELEASE_0.7.2_RC2.md`。

> **rc2 发布验证**：168 个 Android 单测通过，Release 构建通过，完整 Release lint 为 0 errors、228 warnings、5 hints；APK v2 签名有效，版本和固定证书均已核验。发布入口：https://github.com/yz8023/KeyLab/releases/tag/v0.7.2-rc2 。

> **2026-12-05 验证结果**：`:app:testDebugUnitTest` 通过 17 个测试类、164 个用例，失败/错误/跳过均为 0，包含 2 个新增音量路由回归；独立 Java 31 个入口通过（临时免清理 runner，使用相同生产及测试源码）。`:app:lintDebug` 为 0 errors、226 warnings、4 hints；`:app:assembleRelease` 与 `lintVitalRelease` 通过临时 init 以 unsigned 方式成功，终端 `term_1796504734262_14` 退出 0，耗时 9 分 46 秒，完整构建日志为 `/tmp/opencode/keylab-android/rc1-final-build.log`。

> **完整 Release lint**：2026-12-05，`:app:lintRelease` 成功，`lint-results-release.txt` 为 0 errors、220 warnings、4 hints；终端 `term_1796505370634_15` 退出 0，耗时 3 分 51 秒，日志 `/tmp/opencode/keylab-android/rc1-lint-release.log`。候选目录内 APK 元数据及签名检查已完成：包名 `com.arena.sidekeylab`，版本 `0.7.2-rc1` / 14，minSdk 26、targetSdk 35、compileSdk 37，语言 default/en/zh；签名检查符合 unsigned 预期。

> **签名与验收**：rc2 使用新生成的固定 Release 签名，与旧版证书不同。后续构建复用工作区 `keystore/` 中的私钥与配置，公开附件提供证书及指纹；操作见 `.monkeycode/docs/RELEASE_SIGNING.md`。当前目标设备列表为空，自定义相机变焦、厂商窗口实际效果和紧急组合行为继续验收。以下 2026-12-05 记录对应历史 rc1。

禁用状态下被动收到的非法音量事件已避免永久停止桥；已归属按压仍严格校验。中文资源声明 `tools:locale`，应用通过 `resourceConfigurations` 限定 en/zh，以供 lint 正确建立语言模型；较新的 `localeFilters` 单独使用仍无法过滤 lint。无效旧语言值回退为跟随系统。

KeyLab 是通过 Xposed/LSPosed 在 Android 系统框架中处理侧键动作的主模块。这个仓库不提供独立诊断应用。设置 UI 使用 Compose，项目还包含纯 JVM 测试。

- [接手说明：需求、已知事实、风险、架构、构建和后续清单](项目接手说明.md)
- [实验版本说明](实验版本说明.md)
- 文档入口：`.monkeycode/docs/INDEX.md`；架构、接口与开发指南位于同目录。
- 应用 ID：`com.arena.sidekeylab`；Kotlin/Java 命名空间：`com.slimenull.customsidebuttonfunctions`。
- 需要 Java 21、Gradle 9.3.1、Android SDK API 37；主模块 minSdk 26、targetSdk 35。
- 检查命令：`./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`；纯 Java 测试入口为 `bash tests/run-pure-tests.sh`。当前 SDK/JDK 构建环境在 `/tmp/opencode/keylab-android`；rc2 使用正常 Release 签名配置，历史强制 unsigned 脚本仅用于验证。
- 正式签名材料、设备日志和用户私有资料不在此仓库，请通过安全的私下渠道转交。

许可及第三方说明见仓库中的 LICENSE 文件及 `THIRD_PARTY_NOTICES-ZeroUI.md`。
