# KeyLab — 交接中的实验项目

> **0.7.1 是未完成、未实机验证的实验集成版，不是正式成品。** 请先阅读 [项目接手说明](项目接手说明.md)。拍照键自定义变焦没有接入；四键、组合和小窗新功能的目标设备效果及安全性均未证实。实验开关默认关闭。

KeyLab 是通过 Xposed/LSPosed 在 Android 系统框架中处理侧键动作的主模块。这个仓库不提供独立诊断应用。设置 UI 使用 Compose，项目还包含纯 JVM 测试。

- [接手说明：需求、已知事实、风险、架构、构建和后续清单](项目接手说明.md)
- [实验版本说明](实验版本说明.md)
- 应用 ID：`com.arena.sidekeylab`；Kotlin/Java 命名空间：`com.slimenull.customsidebuttonfunctions`。
- 需要 Java 21、Gradle 9.3.1、Android SDK API 37；主模块 minSdk 26、targetSdk 35。
- 运行 `./gradlew :app:testDebugUnitTest` 和 `./gradlew :app:assembleRelease`；也可运行 `bash tests/run-pure-tests.sh`。
- 正式签名材料、设备日志和用户私有资料不在此仓库，请通过安全的私下渠道转交。

许可及第三方说明见仓库中的 LICENSE 文件及 `THIRD_PARTY_NOTICES-ZeroUI.md`。
