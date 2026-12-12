# 按键自定义 · 原生设置页 0.4.4 正式版

包名：`dev.keylab.nativepages`；versionCode：27。
作用域：`com.oplus.gesture`、`com.android.settings`。兼容性依据本机 ROM 实测，其他 ROM 需重新核对接口。

## 本次更新

### 1. 当前应用直接转后台
“当前应用转后台”和“当前应用后台 / 前台切换”改用 ROM 的 `moveTaskToBack`，不再先切小窗。全屏任务测试保持 `mode=1 / scenario=0`，不调用 `toggleFlexibleWindow`，从调用链上去掉缩窗及其阴影过渡。

选择这两项动作时，新增“同时从最近任务中隐藏”：
- 默认关闭：应用转后台，保留最近任务卡片；旧配置默认按此解释。
- 开启：应用转后台并排除最近任务卡片，不结束应用、不清除任务。
- 通过“恢复后台应用到前台”或切换动作恢复后，撤销本模块设置的卡片隐藏。
- 保留一个待恢复任务；已有尚未恢复的后台任务时阻止覆盖记录。
- 恢复记录保存至系统设置，手势进程重启后可恢复；记录仅在本次开机、原任务仍存在时有效。应用仍受系统内存回收策略影响。

这里的“任务栏”按手机的“最近任务 / 多任务卡片”实现，不涉及其他应用自己绘制的桌面栏、Dock 或通知。
原有独立小窗动作保留；只替换上述两个后台动作的实现，不主动修改用户已保存的按压配置。

### 2. MT Bash 解释器预设
Shell 高级设置新增“MT Bash”。选择后解释器保存为 `mt` 并选择 Root 身份：
- 使用本机已安装的 `/data/user/0/bin.mt.plus/files/term/bin/bash`。
- 通过 `nsenter -t 1 -m` 进入正确挂载环境，设置 MT 的 `PREFIX`、`PATH`、`LD_LIBRARY_PATH`。
- 使用 `--noprofile --norc`，不读取终端启动脚本，不打开 MT 终端界面，不复制其可执行文件或用户数据。
- 先在 MT 管理器安装终端环境；缺少运行环境会输出明确错误。
- 默认解释器仍是系统 sh；MT 是新增可选预设。命令与 `.sh` 脚本均支持，超时、停止及回执机制沿用原实现。

### 3. 模块入口不再遗留“手势体感”任务
该任务名称属于原生按键设置页的宿主 `com.oplus.gesture`，并非另开一个手势主页面。
从模块首页进入时：
- 为临时页面标记 `dev.keylab.FROM_MODULE`，在最近任务中排除；退出到后台后移除该临时任务。
- 只清理带模块入口标记的原生按键页，不停止手势服务，不处理系统其他设置页面。
- 导入脚本调用系统文件选择器时暂缓清理；配置重建时也不误删。
- 生命周期改为 `Application.ActivityLifecycleCallbacks`，修复原 `Activity.onPostResume` Hook 在部分调用链未触发的问题。

0.4.3 的 Root 权限修复、运行时状态检测、SVG 首页图标和配置导入/导出继续保留。

## 使用
1. Vector / LSPosed 中启用本模块并配置两个作用域。
2. 向模块本体授予 Root，以使用首页快捷打开、备份和作用域重启。
3. 打开任一按键配置，选择“当前应用转后台”或“当前应用后台 / 前台切换”，按需勾选“同时从最近任务中隐藏”并保存。
4. MT Bash 入口在 Shell 高级设置；选择预设后检查 Root 身份及 MT 终端环境。

## 验证结果与范围
- 同签名临时 instrumentation 在模块应用 UID 10688 下调用左右页面处理函数，记录 `NATIVE_PAGE_OK`、`MODULE_PAGE excluded=true` 和 `REMOVE_MODULE_TASK`。
- 手势服务 UID 10280 下使用 DUMP 权限诊断通道，明确指定计算器原任务测试后台动作。确认 mode=1 / scenario=0、默认最近任务仍可见、开启选项后最近任务不返回该任务、恢复后重新出现。
- 在隐藏期间重启手势进程，记录 `BACKGROUND_RECORD_RECOVERED`，同一 task 恢复成功。
- 模块真实 ShellRunner 执行 MT 命令与脚本，均 `exit=0`，回执输出 `BASH=5.2.37(1)-release`、UID 0。
- 选项编码、默认值、配置备份往返、MT 身份约束等模型测试通过；13 项基础静态检查及 0.4.4 定向静态回归通过。
- 两作用域返回 v0.4.4 的实时状态；APK v2/v3 签名、安装包/交付包哈希核对通过。临时测试应用已卸载。
- 未使用模拟点击、滑动或按键注入。以上是调用链与运行状态验证，实体按键、文件选择器视觉流程及动画体感仍需用户实测；未宣称所有历史动作完整回归。

## 构建

```sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME=/opt/vector-build-sdk
sh build-local.sh
python3 tests/test_source.py
python3 tests/test_release_044.py
```

本地脚本依赖 SDK 的 `platforms/android-37.0/android.jar`、`build-tools/37.0.0/lib/d8.jar`、`apksigner.jar` 与 `$ANDROID_HOME/aapt2`。Gradle 工程保留，正式包以本地脚本产物为准。
源码 ZIP 包含 Java、SVG、依赖 JAR、arm64 DexKit 库、构建脚本和本次测试源码；不含签名私钥、构建缓存与 `local.properties`。首次自行构建生成的新签名与交付包不同，覆盖安装需使用一致签名。
第三方许可见 `vendor/`。
