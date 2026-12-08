# KeyLab 0.7.2-rc2 签名预发行版

版本：`0.7.2-rc2`，versionCode：`15`，应用包名：`com.arena.sidekeylab`。

## 本次更新

- 调整为首页、四键、工具、设置四页导航，采用 NEW-UI 组件风格，增加配置概览、四键卡片与手势选项卡。
- 启用四键时迁移旧侧键动作和媒体组合，保留已有新绑定、全局及单手势有效振动设置；自定义旧键码保留为显式冲突。
- 修复 raw 输入时钟转换、源事件排序、电源介入后的取消和释放，以及设置变化时的释放处理。
- 首页增加实时桥查询，展示来源、停止原因和超时；修复接收器注册标志、reader 退出状态和内部错误分类。
- 增加精确任务身份的小窗后台恢复，以及交换第二步明确拒绝后的受约束补偿。
- 修复中文布局资源元数据，保留旧侧键、摩斯、滑动、备份和诊断等配置入口。
- 生成并固定新的 Release 签名，后续版本复用相同私钥库。

## 签名与安装

本次发布提供已签名 Release APK。证书 SHA-256：

```text
DAD606176A5B9AD9CA152C8D364187FF48FBE26AC91BA11752E0E28389C5B855
```

新证书与历史 0.7.1 证书不同，Android 会阻止直接覆盖旧签名安装。已有安装需要先备份配置并安排迁移。新签名系列的后续版本将持续使用该证书，并递增 versionCode。

私钥库与口令固定保存在项目工作区受忽略的 `keystore/` 目录。公开证书随附件提供；跨工作区持续发布需要私下备份和恢复原 `keystore/` 目录。完整操作见 `.monkeycode/docs/RELEASE_SIGNING.md`。

## 验证

- 最近一次 Debug 验证：168 个 Android 单测通过，32 个独立 Java 测试入口通过；Debug lint 为 0 errors、234 warnings、5 hints。
- 本次 `:app:testDebugUnitTest :app:assembleRelease :app:lintRelease` 成功；17 个测试类、168 个用例，失败/错误/跳过均为 0。
- 完整 Release lint：0 errors、228 warnings、5 hints。
- APK 已通过 `apksigner verify --verbose --print-certs`，v2 签名有效，证书与固定公开证书一致；元数据核验为 `0.7.2-rc2` / 15。
- 完整构建日志：`/tmp/terminal_term_1796519242652_25.log`，退出 0，耗时 6 分 49 秒。

## 已知验收边界

- 自定义相机变焦仍缺可信相机预览和触摸归属生产来源；原厂及第三方相机兼容待完成。
- 小窗厂商接口效果、边缘收起、恢复误触录音根因及紧急组合行为需要 PLG110 / Android 16 目标设备验收。
- 当前环境缺少连接的目标设备。本版本为预发行版，设备功能验收持续进行。

## 附件

- `keylab-0.7.2-rc2.apk`：已签名 Release APK。
- `keylab-0.7.2-rc2-source.zip`：本次实际工作区源码快照，包含版本配置、测试、文档及签名初始化脚本。
- `keylab-release-certificate.crt`：公开签名证书。
- `APK_SIGNATURE.txt`、`APK_METADATA.txt`：签名与版本校验记录。
- `SOURCE_FILES.sha256`、`SHA256SUMS.txt`：源码文件及发布附件校验清单。
- `RELEASE_NOTES.zh-CN.md`：中文发布说明。

GitHub 自动生成的源码包对应标签基线；复现本次发布应使用上述 `keylab-0.7.2-rc2-source.zip`，并自行配置签名材料。私钥、口令、用户原始诊断及私有资料均排除在公开附件之外。
