# KeyLab · 按键自定义原生设置页

当前版本 **0.3.10-native-actions**，包名 `dev.keylab.nativepages`。

本次以原生设置页模块替换仓库旧实现，旧代码保留在 Git 提交历史中。版本号采用当前模块自身版本序列，与旧仓库 0.7.x 不连续。当前 APK 是独立包，不覆盖旧包。

## 功能
- 设置首页“快捷键”下方增加“快启键”，右侧使用系统原生 `magic_cube_ic_right` 图标。
- 在原生 Spruce 设置页内配置左右键单次、双次和长按；左侧显示三项配置，右侧保留原生相机相关设置。
- 双击、长按仅自定义执行；旧 ORIGINAL 按 NONE 处理，执行失败无系统动作回退。
- 媒体、响铃、相机、手电筒、截屏、锁屏、控制中心、系统录音、常用功能、小布快捷指令、自定义 Activity/URI/Shell。
- 四项小窗接口直调：切换小窗/全屏、移到后台、交换、恢复为全屏。没有模拟滑动、点击或按键注入。迷你收起已移除。

## 安装
1. 安装 Release APK，在 Vector/兼容 libxposed 的框架中启用模块。
2. 作用域为 `com.oplus.gesture` 和 `com.android.settings`。
3. 使用模块内“一键重启作用域（Root）”或自行重启这两个应用。
4. 从系统设置或模块入口进入原生页面配置。小布快捷指令参数为真实 `tag`。

## 构建
此发布包使用 `build-local.sh` 构建，要求 JDK 21、Android 平台 android-37.0、Build Tools 37.0.0、Python 3。

```sh
export JAVA_HOME=/path/to/jdk21
export ANDROID_HOME=/path/to/android-sdk
sh build-local.sh
```

脚本在 `build/` 生成调试签名和 APK；仓库不含签名私钥。新生成密钥与已发布 APK 签名不同。Gradle 工程保留，完整 Gradle 构建未在本轮验证。
依赖随源码提供：libxposed API/Service、DexKit、FlatBuffers、Kotlin stdlib；原生库当前仅 arm64-v8a。

## 验证边界
构建签名、安装包哈希、右侧图标加载、23个动作ID分支检查已通过；四项小窗实现观察到成功状态。录音/支付扫码/闪记/快捷指令新增接口已接入并核对入口，未逐项实际触发；实体按键和相机独立进程冲突抑制仍待实测。详见 `CHANGELOG.md`。

## 许可与历史
保留仓库原有许可文本和第三方声明；第三方依赖遵循各自许可。源码提交不含签名私钥、本机路径、缓存、个人配置或访问凭据。
