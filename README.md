# KeyLab

Android / LSPosed 侧键功能项目，界面基于 ZeroUI 模板。

> **开发中，尚无正式版本。** 目前四键、拍照键滑动变焦、系统安全组合及同任务小窗切换尚未在目标设备完成验证。滑动变焦的执行器尚未连接实际滑动事件；不能认为已经可用。历史侧键与光标路径也不能保证兼容所有系统组合。请勿将此源码或构建结果视为正式发布。

## 开发和测试

需要 JDK 21、Android SDK 和 Gradle Wrapper。Android 单元测试：`./gradlew :app:testDebugUnitTest`；纯 Java 逻辑测试：`sh tests/run-pure-tests.sh`。这些测试不替代实机验证。

源码不包含设备报告、设备厂商提取文件、个人交接材料或签名密钥。应用签名使用者应自行安全管理；不同签名无法覆盖安装已有应用。请勿将密钥加入仓库。

## 署名和许可

- 原始侧键项目：[SlimeNull/OppoCustomSideButtonFunctions](https://github.com/SlimeNull/OppoCustomSideButtonFunctions)，LGPL-3.0，详见 `LICENSE-LGPL-3.0.txt` 和应用内许可。
- ZeroUI 模板及其他第三方依赖、组件和素材的署名与许可证详见 `THIRD_PARTY_NOTICES-ZeroUI.md` 与 `app/src/main/assets/licenses/`。仓库保留 GPL-3.0、LGPL-3.0 和 Apache-2.0 许可文本。
