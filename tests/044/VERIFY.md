# 0.4.4 可复现定向验证

在工程根目录构建模块与临时探针：

```sh
sh build-local.sh
python3 tests/test_source.py
python3 tests/test_release_044.py
sh tests/044/probe/build.sh
```

安装同签名模块和临时探针，在 Android shell 执行：

```sh
pm install -r /data/local/tmp/keylab-native-0.4.4.apk
pm install -r /data/local/tmp/keylab-launch-probe044.apk
am instrument -w -e mode model dev.keylab.probe/.LaunchProbe
am instrument -w -e mode mt dev.keylab.probe/.LaunchProbe
am instrument -w -e mode close -e side left dev.keylab.probe/.LaunchProbe
am instrument -w -e mode close -e side right dev.keylab.probe/.LaunchProbe
```

脚本测试先在 `/data/local/tmp/keylab-mt044.sh` 创建只输出标记和 Bash 版本的测试脚本，再以 `mode=mt-script` 运行。临时测试包只用于同签名测试，结束后 `pm uninstall dev.keylab.probe`。

后台测试先打开计算器，确认其最新 taskId，始终用 `--ei task <TASK_ID>` 明确指定，避免前台有其他小窗时选错任务：

```sh
am broadcast --user 0 -a dev.keylab.nativepages.WINDOW_DIAGNOSTIC -p com.oplus.gesture --es action BACKGROUND_CURRENT_APP --ei task <TASK_ID> --es arg '{"keylabBackground":1,"hideRecents":false}'
am broadcast --user 0 -a dev.keylab.nativepages.WINDOW_DIAGNOSTIC -p com.oplus.gesture --es action RESTORE_BACKGROUND_APP
am broadcast --user 0 -a dev.keylab.nativepages.WINDOW_DIAGNOSTIC -p com.oplus.gesture --es action TOGGLE_CURRENT_APP_BACKGROUND --ei task <TASK_ID> --es arg '{"keylabBackground":1,"hideRecents":true}'
```

核对 `DIRECT_BACKGROUND mode=1 raw=1 scenario=0 recents=true/false`。隐藏后可仅停止/重启 `com.oplus.gesture`，再发 `TOGGLE_CURRENT_APP_BACKGROUND`，应见 `BACKGROUND_RECORD_RECOVERED`、`RECENTS_EXCLUDE excluded=false`、`DIRECT_FOREGROUND`。

`dumpsys activity recents` 的原始列表仍可保存任务对象；卡片是否被排除应核对 `isForceExcludedFromRecents` 和系统 recent-task 查询结果，不以对象尚在 dumpsys 中误判隐藏失败。

最终成功日志见 `tests/044/final/`。恢复记录为空表示本次验证已经恢复测试任务。测试途中出现过前台切换导致的 `target changed`，后续在单次命令中先启动、锁定计算器后完成复测；成功记录以 `direct-final.txt`、`hidden-restart-final.txt` 为准。
