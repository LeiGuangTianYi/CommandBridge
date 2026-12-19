# Command 直通 1.0

为一加 OPD2413 的 ColorOS 15.0.1 / Android 15 编写的 LSPosed 模块。无需在 Windows 上安装程序。默认只对前台 ToDesk 生效，包括它的设备列表和远控窗口。未选中的应用继续使用原来的系统快捷键。

## 设置

1. 安装 APK，在 LSPosed 中启用「Command 直通」，勾选「系统框架」，重启平板并解锁。
2. 打开「Command 直通」。应显示「系统框架已读取配置」和一个应用 ToDesk。点「按键测试」可以单独检查平板分发路径。单按左右 Command，再分别按 Command + E。此测试不连接电脑。
3. 在 ToDesk 进入一台已授权的 Windows 电脑的实际控制画面，点一下远端桌面。单按任一 Command 应打开开始菜单，再按应关闭。按 Command + E 应打开文件资源管理器。若只是平板不再打开邮件，但电脑无反应，需要检查远控客户端的键盘转发。
4. 点按键行可改规则或恢复系统处理。选择应用会添加左右 Command。移除应用可恢复原有快捷键。修改通常会在几秒内生效。切换规则、窗口或断开前请松开按键。

- 「直通」保留原始事件及左右之分，实际远端是否能识别取决于客户端。此功能只需要系统框架作用域。
- 「改为」可在修饰键之间以及普通键之间分别映射。需要在 LSPosed 中额外勾选对应应用，并完全退出后重新打开该应用。屏蔽修饰键时也建议这样做，以同步清除其他键的修饰状态。仅屏蔽普通键不需要应用作用域。
- 规则按前台窗口的应用身份匹配，不能区分同一应用内的不同页面。仅匹配主用户、具有独立应用 UID 的普通应用窗口和外接全字母键盘。不会接管电源、Home、音量等系统控制键。测试页仅在它自己有焦点时额外放行测试键。
- 模块不申请网络权限，不保存键入内容。配置保存在模块私有偏好中。系统进程在后台读取规则，已配置应用仅可查询自己的映射。固件更新可能改变系统内部方法，届时应重新验证。
- 停用方法为移除应用规则，或在 LSPosed 关闭此模块后重启平板。无需改动系统键盘布局文件。

## Windows 本地构建

依赖 JDK 17、Android SDK Platform 34、Build Tools 34.0.0、Xposed API 82（仅用于编译）。使用 PowerShell 7。确保已设置 ANDROID_HOME，且 javac、java、jar、keytool 在 PATH 中。

    .\build.ps1 -XposedJar 'D:\path\api-82.jar'

省略 XposedJar 时使用当前用户 Gradle 缓存。生成文件位于上一级 build 目录。首次构建会创建本机签名文件，请自行妥善保管。源码包不包含签名私钥。用不同签名安装时，需先卸载原包并重新配置作用域。

运行纯 Java 规则测试

    javac -encoding UTF-8 -d ..\build src\io\local\commandbridge\Rules.java tests\RulesTest.java
    java -cp ..\build io.local.commandbridge.RulesTest

## 设计参考

- https://github.com/himlijnn/oplus_keyboard_free
- https://github.com/LazuliKao/RemoteMate
- https://developer.android.com/reference/android/view/KeyEvent
- https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android15-release/services/core/java/com/android/server/policy/PhoneWindowManager.java

以上开源项目用于对比功能。此包按本机系统的按键分发接口独立实现，不含上述两个模块的 APK、源码、系统镜像、调试记录或设备标识。
