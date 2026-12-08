# KeyLab 固定发布签名

从 `0.7.2-rc2`（versionCode 15）开始，项目使用本次生成的持久 Release 签名。

证书 SHA-256：`DAD606176A5B9AD9CA152C8D364187FF48FBE26AC91BA11752E0E28389C5B855`。证书有效期至 2054-04-23。

## 保存位置

- 私钥库：`keystore/keylab-release.p12`，PKCS12，RSA 3072。
- 构建配置：`keystore/keystore.properties`，包含私钥库路径、别名和口令。
- 公开证书：`keystore/keylab-release-certificate.crt`，随 Release 附件公开。
- `.gitignore` 已忽略 `keystore/` 与私钥库格式；源码归档排除该目录。

私钥与口令均固定保存在项目工作区，后续构建直接复用。需要迁移工作区时，应将整个 `keystore/` 目录通过私有渠道备份和恢复。私钥库与配置共同构成后续升级所需的签名材料。

## 生成与复用

仅在首次初始化发布签名时运行：

```bash
python3 scripts/generate-signing-key.py
```

脚本通过系统 PATH 中的 JDK `keytool` 生成签名，采用随机口令和受限文件权限；检测到已有私钥库或配置时停止，保护已有签名身份。

后续使用 JDK 21、Android SDK API 37 构建：

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease :app:lintRelease
```

`app/build.gradle.kts` 自动读取 `keystore/keystore.properties`。CI 也可通过 `KEYLAB_STORE_FILE`、`KEYLAB_STORE_PASSWORD`、`KEYLAB_KEY_ALIAS`、`KEYLAB_KEY_PASSWORD` 提供同一签名。此前强制 unsigned 的临时 init 仅用于历史验证；正式发布使用正常 Release 签名配置。

## 安装兼容

本次证书是新签名，与历史 0.7.1 的证书不同。Android 对相同包名的覆盖升级校验证书，因此旧签名安装需要先备份配置并制定迁移方案。当前新证书签名系列的后续版本，通过复用该私钥库并递增 versionCode 支持覆盖升级。

签名校验报告与 SHA-256 校验清单随每次发布提供；设备行为与功能验收单独记录。
