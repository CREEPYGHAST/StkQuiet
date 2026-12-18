# StkQuiet · STK 静默拦截

面向 HyperOS 的 LSPosed API 102 模块。默认过滤中国移动话费账单查询弹窗，并静音无界面的 SIM 工具包（STK）提示音和振动。0 级短信（闪信）弹窗可单独控制。

[下载签名 APK](https://github.com/CREEPYGHAST/StkQuiet/releases/latest) · [反馈兼容性问题](https://github.com/CREEPYGHAST/StkQuiet/issues)

## 安装

1. 需要支持现代 API 102 的 LSPosed。模块最低安装版本为 Android 10，实际兼容性还取决于系统应用版本。
2. 如果用过包名为 `dev.stkquiet` 的测试版，先在 LSPosed 中停用它。公开版包名为 `io.github.creepyghast.stkquiet`，需单独安装并重新设置。请勿同时启用两个版本。
3. 在 LSPosed 中启用模块，使用声明的作用域 `com.android.stk` 和 `com.android.mms`。不需要另选电话、系统框架或系统服务。保持原厂 STK 和短信组件启用。
4. 打开「STK 静默拦截」，确认配置服务已连接，保存设置并重启。首次打开闪信拦截后需重启，短信进程才会安装相应 Hook。
5. 若影响正常 SIM 业务，请在 LSPosed 中停用模块并重启。

## 拦截范围

| 功能 | 默认 | 作用与风险 |
| --- | --- | --- |
| STK 文本 | 开启 | 同时含“中国移动”“话费账单”“查询”时拦截。其他符合这三个关键词的业务也可能被拦截。 |
| 所有非空 STK 文本 | 关闭 | 可能隐藏合法 SIM 业务提示，建议保留默认值。 |
| STK 振动和提示音 | 各自开启 | 仅处理无界面的 `PLAY_TONE`。声音可能早于文本到达，因此其他无界面 SIM 提示也会静音。 |
| 带界面的提示音和振动 | 关闭 | 只扩大静音范围，不隐藏 ToneDialog。 |
| 0 级短信 | 关闭 | 只处理系统短信应用中匹配的闪信弹窗，开启可能导致合法闪信丢失。 |
| 调试日志 | 关闭 | 仅在排查时启用。模块不记录消息正文和号码。 |

模块不申请 Android 权限，不联网，不运行常驻服务、轮询或 WakeLock。配置通过框架的 RemotePreferences 更新。没有针对来电、普通短信或小区广播紧急警报的拦截逻辑。

## 兼容性和验证

依据 HyperOS 的 SIM 工具包 17（37）与短信 18.0.0.48（180000048）核对了调用点。其他系统版本、运营商定制路径或第三方短信应用可能不匹配。

- 文本在原厂弹窗接口处理，核对目标组件和卡槽，沿用原厂确认或取消响应。反射失败时放行。
- 音效仅在 STK 播放方法的当前线程内，匹配播放器或振动器实例时拦截，保留停止计时、资源释放和终端响应。
- 闪信仅在短信接收方法处理期间匹配 ClassZeroActivity 及其附加字段。STK 文本和闪信是独立路径。
- 通过 13 项策略检查、31 项 JVM Hook 模拟检查及 Android Lint。测试版在关闭闪信拦截时收到本地模拟闪信并亮屏。尚未在公开版上验证真实运营商指令的拦截、开启闪信后的效果及实际功耗。

遇到问题时，请提供系统和框架版本、目标应用版本、开关状态及已脱敏的模块日志。请勿公开短信内容、电话号码、设备标识或完整系统日志。

## 构建

使用完整 JDK 21、Gradle 9.4.1、AGP 9.2.1、Android SDK Platform 37.0 与 Build Tools 36.0.0。源码使用 Java 17。设置 `JAVA_HOME`、`ANDROID_HOME` 后执行以下命令。

```sh
gradle :app:assembleDebug :app:lintDebug
gradle :app:assembleRelease
```

Windows 可运行 `./build.ps1` 下载并校验 Gradle，生成调试包。运行 `./tests/test.ps1` 可在本机执行策略与 Hook 模拟测试。Release 构建默认未签名，需要使用自己的密钥签名。项目不包含系统 APK 或签名私钥。
