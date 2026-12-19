# Command 直通 1.3

这套工具用于一加平板 OPD2413（ColorOS 15.0.1、Android 15）通过 ToDesk 5.5.0.0 操作 Windows。默认仅当 ToDesk 的普通应用窗口有输入焦点时启用，包含设备列表和远控页面。键盘必须连在平板上。其他应用、平板桌面和锁屏继续使用系统按键。

## 使用

1. Windows 运行 CommandBridge-Windows.exe。窗口显示「已启用 / ToDesk」后可以点「隐藏到托盘」。双击托盘图标可查看状态。右键可暂停、继续、松开 Win 或退出。关闭窗口也会隐藏到托盘。
2. 平板安装 CommandBridge-1.3.apk。在 LSPosed 启用「Command 直通」，作用域只勾「系统框架」。不要勾选 ToDesk 本身。首次启用或更新系统框架代码后重启平板并解锁。
3. 打开「Command 直通」查看设置。默认只有 ToDesk，左 Command 选择「左 Win · 电脑中转」，右 Command 选择「右 Win · 电脑中转」。改动会自动保存，不用重启。若刚解锁后未读入，可打开设置页主动刷新。
4. 将蓝牙键盘切到平板通道，本机对应 Cube Pocket Keyboard 3。用平板上的 ToDesk 连接 Windows，点击远端桌面。单按 Command 可测试开始菜单，Command + E 可测试文件资源管理器。无需按 Fn。无需保持 USB 连接。

## 两种发送方式

- 电脑中转适合不能直接传送 Meta 的客户端。平板将左右 Command 分别转换为 F10 配合 F11 或 F12 的短前缀，保留 F11 或 F12 的按下和松开。电脑端还原为对应的左右 Win。只有运行电脑端工具才可使用这个模式。请先开启工具，避免中转按键被前台软件处理。
- 原键直通会把原始 Meta 按键交给客户端，适合能自行转发 Win 的远控软件。「按键测试」页只检查平板能否分发 Meta，不会连接 Windows。
- 选择应用可添加其他有启动图标的应用，点单条按键规则可改键、屏蔽或删除。支持同类普通键及修饰键互换。实际组合键支持取决于相应客户端，新应用需要单独测试。

## 注意事项

- Windows 中转程序在检测到 ToDesk 进程时识别 F10 按住后 240 毫秒内按 F11 或 F12 的组合。它无法辨别同样的组合是否来自本地键盘。普通 F11、F12 保持原功能，单按 F10 可能延迟至松开或最多约 240 毫秒。若需要使用这两组本地快捷键，请先暂停中转。
- 切换窗口、断开会话或暂停前请松开所有按键。若远端丢失了松开事件，可在托盘菜单点「松开 Win」。工具设有约 12 秒的自动松开保护。左右计数仅在内存里保留，退出后清零。
- 程序不保存键入内容，不连接网络。平板设置由模块本地保存。模块启动时会先检查当前配置是否为默认 ToDesk 规则，用户解锁后自动重试加载自定义配置。框架组件只在主用户、无共享 UID 的普通应用窗口中处理外接全字母键盘。系统升级后建议复测。
- Windows 登录启动项指向当前执行文件，并带有 --tray 参数。若移动可执行文件，需要同步更新快捷方式。删除当前用户启动目录中的 CommandBridge.lnk 可以取消登录自启。要停用平板映射可移除 ToDesk 规则，或关闭 LSPosed 模块后重启。没有安装 KSU 开机脚本，也没有更改系统键盘布局。

## 使用 PowerShell 7 从源码构建

Android 构建需要 JDK 17、Android SDK Platform 34、Build Tools 34.0.0 和仅用于编译的 Xposed API 82。设置 ANDROID_HOME，将 java、javac、jar、keytool 放入 PATH。Windows 端使用 .NET Framework 4.x 的 C# 编译器。

    .\build.ps1 -XposedJar 'D:\path\api-82.jar'
    .\windows\build.ps1 -Output "$PWD\CommandBridge-Windows.exe"

省略 XposedJar 时使用当前用户的 Gradle 缓存。Android 输出位于上一级 build 目录，首次构建会创建签名文件。请妥善保管。此包不含签名私钥。不同签名的安装包不能直接覆盖，重新安装后需确认作用域。

### 规则测试

    javac -encoding UTF-8 -d ..\build src\io\local\commandbridge\Rules.java tests\RulesTest.java
    java -cp ..\build io.local.commandbridge.RulesTest

### 参考资料

- https://github.com/himlijnn/oplus_keyboard_free
- https://github.com/LazuliKao/RemoteMate
- https://developer.android.com/reference/android/view/KeyEvent
- https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android15-release/services/core/java/com/android/server/policy/PhoneWindowManager.java

已参考以上项目的功能说明。本项目独立编写，不包含这些项目的二进制文件或代码。
