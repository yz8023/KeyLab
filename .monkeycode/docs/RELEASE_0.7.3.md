# KeyLab 0.7.3

版本：`0.7.3`，`versionCode = 19`。本轮集中修正用户配置 UI。

## UI 修正

- 当前使用旧方案时，左键入口 `PHYSICAL_LEFT` 直达 `LegacySideScreen`。
- 其他单键直接进入单击、双击、长按编辑；未启用时显示草稿提示，保留配置。
- 移除按键详情的方案卡及音量跳转混合页，移除 `BindingEditor` 重复能力说明。
- legacy 组合从 `Other` 独立到组合页，页面名称统一为“组合键配置”。

## 配置与验证

settings/runtime 算法保持原有实现，既有配置保留。本轮变更范围为 UI 入口、布局及文案。

本轮 `:app:testDebugUnitTest` 通过 27 类、260 tests，failures / errors / skipped 均为 0；`:app:assembleRelease` 成功；`:app:lintRelease` 为 0 errors、261 warnings、6 hints。构建终端退出码为 0，耗时 5 分 37 秒。

APK 已核验为 `com.arena.sidekeylab / 0.7.3 / code 19`，使用固定证书、APK v2 单签名者签名。证书 SHA-256：`dad606176a5b9ad9ca152c8d364187ff48fbe26ac91ba11752e0e28389c5b855`。

APK SHA-256：`577550bfe41bb243dfa58586eb21b98a85cddd5913626c945aa4eb6fd12e716f`。

打包脚本已通过源码 ZIP 逐文件 SHA-256、CRC 和 8 个附件检查，目录为 `app/build/outputs/candidate/0.7.3`。附件摘要见 `SHA256SUMS.txt`。完整工作区源码使用 `keylab-0.7.3-source.zip`；发行标签及 GitHub 自动生成的源码归档对应历史提交基线。本轮源码保持未提交状态。

发行地址：https://github.com/yz8023/KeyLab/releases/tag/v0.7.3 。0.7.2 的测试和交付记录保留在 `RELEASE_0.7.2.md`，结果归属原版本。

## 设备验收

真机 UI、实体按键、组合键与音量键共存、厂商窗口行为仍待设备验收。安装后完整重启设备，确认 system_server 加载版本为 `0.7.3 / code 19`，再检查各按键入口、单击/双击/长按以及独立组合键页面，并验证既有配置保留。
