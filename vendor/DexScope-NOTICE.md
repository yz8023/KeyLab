# 第三方组件与参考来源

DEXFORGE 的参考源码使用 MIT 许可证，对应文本保存在 `licenses/DEXFORGE-MIT.txt`。BlackDex 的参考源码使用 Apache-2.0 许可证，对应文本保存在 `licenses/BlackDex-Apache-2.0.txt`。

Frida 注入器版本为 17.9.6，预编译程序位于 `bin/frida-inject`。项目和对应源码可从官方仓库及版本标签取得。[Frida 项目](https://github.com/frida/frida/tree/17.9.6)

JavaScript Agent 使用 frida-java-bridge 7.1.0。该组件 package.json 声明 `LGPL-2.0 WITH WxWindows-exception-3.1`，实际使用的源码随包保存在 `third_party/frida-java-bridge`。[frida-java-bridge 项目](https://github.com/frida/frida-java-bridge)

Agent 还包含 buffer 6.0.3、base64-js 1.5.1 和 ieee754 1.2.1。对应源码及许可证随包保存在 `third_party`。

原生扫描程序静态链接 OpenSSL 与 zlib，构建依赖可由所用 Linux 发行版提供。附带构建脚本使用 C++17、OpenSSL SHA 和 zlib 接口。

本版参考了frida-dexdump的特征搜索与结构验证流程，以及DexHunter的映射、范围和读取校验思路。来源固定到以下提交。

- [hluwa/frida-dexdump，d4b7d24](https://github.com/hluwa/frida-dexdump/tree/d4b7d24a8ce0dada17fb1ce9849a8c1cffcb2cae)
- [Mufanc/DexHunter，0e6b6e6](https://github.com/Mufanc/DexHunter/tree/0e6b6e6d74b5341c0bed6f85009ebee2d0ca281e)
