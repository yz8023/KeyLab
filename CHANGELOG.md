# 按键自定义原生设置页 0.3.10

## 本次变更
- 快启键使用系统设置右侧原生图标 `magic_cube_ic_right`，保留原生主题、尺寸和背景；移除复制快捷键图标的逻辑。
- 补齐系统录音：调用 `oplus.intent.action.START_RECORD_FROM_CUBE_BUTTON`，由系统录音透明入口处理开始/结束。
- 补齐常用功能：微信付款码/扫一扫，支付宝付款码/收款码/扫一扫，一键闪记，小布记忆。
- 补齐小布快捷指令：调用 `FunctionSpecProvider.execute_one_shortcut`，参数为实际快捷指令 tag。
- 媒体动作使用 `MediaController.TransportControls`，没有媒体按键注入。
- 保留四项接口直调小窗动作：切换小窗/全屏、后台隐藏、交换、恢复全屏。
- 移除状态验证不稳定的“系统迷你收起小窗”；旧配置该值迁移为 NONE。没有模拟滑动、点击、触摸或按键注入实现，也没有模拟回退。

## 已验证
- APK v2/v3 签名校验通过；versionCode=13，versionName=0.3.10-native-actions。
- 最终安装成功，安装包与设备 base.apk 的 SHA-256 一致。
- 运行日志确认 ENTRY_ICON_OK side=right resource=magic_cube_ic_right；两侧原生页面挂载记录存在。
- 23个可选动作ID都有执行分支，静态检查无手势/触摸/按键注入API。
- 四项小窗核心实现于本轮0.3.9实测观察到切换、隐藏、恢复和交换成功；0.3.10未修改这些执行分支。
- 设备解析确认系统录音透明入口、微信快捷入口、支付宝Scheme入口、一键闪记服务、小布记忆Activity及小布快捷指令Provider存在。

## 验证边界
- 新增录音、支付/扫码、闪记及小布快捷指令已经接入；本轮未自动触发这些业务，实际效果仍待配置后按实体键验证。
- 小布快捷指令需要真实tag，界面名称不是tag；未提供tag时未执行快捷指令。
- 实体键单击/双击/长按、相机独立进程冲突抑制未作为本轮通过项。
- 部分窗口操作在系统动画或目标切换期间可能被ROM拒绝；失败会记录并提示，不调用模拟手势。

## 文件
- KeyLab-NativePages-0.3.10.apk：已安装同版包。
- KeyLab-NativePages-0.3.10-source.zip：源码、依赖及构建脚本，不含签名私钥。
- static-check.txt / installed.txt：检查结果。
