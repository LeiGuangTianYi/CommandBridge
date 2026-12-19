# Command 直通 · CommandBridge

把外接蓝牙键盘上的左 / 右 Command 键，在指定应用里变成 Windows 的左右 Win 键。

平板用 ToDesk 远控 Windows 时会撞上两个坑：ColorOS 在系统层把 Command 抢去开邮件和小布助手，远控客户端又把 Meta 吞掉甚至换成 Alt。单靠键盘固件或客户端设置都绕不过去，所以这个项目在 Android 系统框架里拦按键、按窗口所属应用查规则，再由一个 Windows 端小程序把能过网的关键码还原成 Win。

- Android 端：LSPosed 模块，作用域只有「系统框架」，minSdk 30 / targetSdk 34
- Windows 端：单个 C# 文件编译的 WinForms 托盘程序，.NET Framework 4.x，无第三方依赖
- 实测环境：一加平板 OPD2413（ColorOS 15.0.1、Android 15）+ Cube Pocket Keyboard 3 + ToDesk 5.5.0.0 + Windows 11
- 当前版本：1.3（versionCode 4）

## 效果

在 ToDesk 远控桌面里：

- 单按左 / 右 Command → 打开 Windows 开始菜单
- `Command + E` → 打开文件资源管理器
- 平板桌面、其他应用、锁屏、系统弹窗一切照旧，小布助手和邮件不会再被误触发

## 为什么不能只改客户端

| 现象 | 原因 |
| --- | --- |
| 单按 Command 弹出邮件、桌面弹小布助手 | ColorOS 在系统层做了按键映射，优先级高于应用 |
| Windows 端只收到 E 和 Alt，收不到 Win | ToDesk 把 Meta 映射成 Alt 或直接丢弃 |
| 换输入法、换键盘布局无效 | 问题在事件分发阶段，不在输入法 |

结论：必须在按键交给应用之前拦截（system_server 的 `interceptKeyBeforeDispatching`），并且准备一条「客户端能转发」的替代通道。F10 / F11 / F12 在这条通道里能原样到达，于是被选为中转码。

## 工作原理

```
蓝牙键盘
   │  InputDispatcher
   ▼
system_server · InputManagerCallback.interceptKeyBeforeDispatching
   │  取目标窗口的 UID → 查该应用的规则
   ├── 放行 ──▶ ToDesk ──网络──▶ Windows（原键直通，依赖客户端转发 Meta）
   ├── 屏蔽 ──▶ 事件被消费，应用收不到
   ├── 改写 ──▶ 注入另一组键码，metaState 按侧别重写
   └── 电脑中转 ──▶ 注入 F10↓ F11/F12↓ F10↑ … F11/F12↑
                                    │
                                    ▼
                        ToDesk ──▶ Windows 端钩子
                                    │ 识别 240ms 内的 F10 + F11/F12
                                    ▼
                              注入左 / 右 Win
```

### 中转协议

| 平板动作 | 平板发出的事件 | Windows 端处理 |
| --- | --- | --- |
| 按下左 / 右 Command | F10 按下 → F11（左）/ F12（右）按下 → F10 抬起 | 认定为中转序列，三个键全部吞掉，改发 Win 按下 |
| 松开左 / 右 Command | F11 / F12 抬起 | 发 Win 抬起 |
| 按住不放 | F11 / F12 保持按住 | Win 保持按住 |
| 240ms 内没有 F11 / F12 | 只是单按了 F10 | 还原成一次正常 F10 点击 |
| 12 秒内没等到抬起 | 丢包或断线 | 自动补发 Win 抬起 |

- 中转事件带 `dwExtraInfo = 0x43425231`（"CBR1"），钩子看到这个标记就跳过，不会自我循环。
- 顺序是「F10 按下 → F11/F12 按下 → F10 抬起」，F10 只当前缀，不参与按住状态。这样即使客户端丢了一个事件，也不会卡住一个 F10。
- 用 F11 / F12 而不是字母，是为了不干扰 E、R、Tab 这类常用组合。代价是本地这两组组合键被占用，见「已知限制」。

## Android 端

### 拦截点

- Hook `WindowManagerService.systemReady`，拿到 system_server 的 Context 后启动配置线程。
- Hook `com.android.server.wm.InputManagerCallback.interceptKeyBeforeDispatching(IBinder token, KeyEvent, int policyFlags)`，在事件分发前处理。
- 目标应用的判定不靠「当前前台是谁」，而是读平台按 input token 维护的快照 `mKeyInterceptionInfoForToken`，从中取 `windowOwnerUid` 和 `layoutParamsType`。分屏、悬浮窗、对话框都不会认错窗口。
- 只接受 `layoutParamsType` 在 1…99 的普通应用窗口，系统窗口一律放行。
- `mPolicy.keyguardOn()` 为真时完全不动，锁屏沿用系统行为。
- 只处理外接实体键盘：设备非虚拟、`isExternal()`、支持 `SOURCE_KEYBOARD`、`KEYBOARD_TYPE_ALPHABETIC`。手机软键盘和虚拟设备不进入逻辑。
- 只处理规则引擎认识的键码（scan code 已知的那批），其余按键零开销放行。

### 注入方式

改写和电脑中转都走 `InputManagerService.injectInputEventToTarget(event, 0, uid)`，按 UID 定向投递，不会落到「随便哪个前台应用」上。注入被拒会在 Xposed 日志里留一条 `key delivery declined`。

### 规则引擎

规则格式为 `包名=源键码:目标,源键码:目标`，多个应用用 `;` 分隔。目标值有四类：

| 目标值 | 含义 |
| --- | --- |
| 不写 / 0 | 沿用系统处理 |
| -1 | 屏蔽，应用收不到这个键 |
| 正数（键码） | 改写成该键 |
| 1001 / 1002 | 电脑中转，对应左 / 右 Win |

- 修饰键可以互换：左 Command → 左 Ctrl 时，`Command + E` 会变成 `Ctrl + E`，metaState 的侧别一并重写。
- 校验规则：修饰键只能换修饰键，普通键只能换普通键；修饰键还可以屏蔽或转成 Win 中转。非法项直接丢弃，不会让整份配置失效。
- 内置默认规则：

```
youqu.android.todesk=117:1001,118:1002
```

### 配置分发

- 数据存在模块自己的 `SharedPreferences("settings")`，通过 `ContentProvider`（`content://io.local.commandbridge.rules/active`）对外提供。
- uid 1000（system）调用 `call("rules")` 拿全量；普通应用只能拿到自己包名那一条，别的包一律返回空。
- system 读到配置后回执 `call("active", 全量字符串, count)`，界面据此显示「系统框架已读取配置 · N 个应用」。
- 加载时机：开机（`BOOT_COMPLETED`）、模块更新（`MY_PACKAGE_REPLACED`）、用户解锁后重试（`UserManager.isUserUnlocked`）、配置变更（ContentObserver）、应用安装或卸载。
- 加载失败不清空已有规则，按 7 秒 × 5 次后退到 60 秒间隔重试。

### 开机可用性的 1 bit 标记

`BootRefresh$StockRules` 是一个永远禁用的空广播组件，只用它的「启用 / 禁用」状态位表达一件事：当前规则是否正好等于本版本内置的 ToDesk 预设。重启后用户还没解锁、provider 拿不到配置时，system 端看到这个位是启用，就先按内置预设工作，等 provider 可用再换成用户配置。除此之外不对外暴露任何键位历史。

### 界面

- 主界面：状态行、应用卡片、每条按键规则（点进去可改键、屏蔽、删除或恢复系统处理）、「选择应用」（只列有启动图标的普通应用，uid ≥ 10000）。
- 选键范围：左右 Command、左右 Ctrl / Alt / Shift、Tab、Esc、Enter、Backspace、Delete、空格、F1…F12、字母、数字。
- 按键测试页：只验证平板能不能把左右 Command 和 `Command + E` 交给应用，不连电脑，用来把「平板没发出去」和「Windows 没收到」分开。

## Windows 端

- 单文件 C#、WinForms + `WH_KEYBOARD_LL` 全局低级键盘钩子，只处理 F10 / F11 / F12，其余按键立即放行。
- 只在检测到 ToDesk 进程时工作（每 4 秒查一次进程名），没运行时状态显示「等待 ToDesk 启动」并复位按键状态。
- 单实例互斥体 `Local\CommandBridge_ToDesk_User_12`，重复启动会提示从托盘打开。
- 托盘菜单：显示状态、暂停 / 继续、松开 Win、退出。关闭窗口等于隐藏到托盘；带 `--tray` 启动时直接隐藏，用于登录自启。
- 界面显示当前状态和左右 Win 的触发次数，计数只在内存里，退出清零。
- 不写文件、不联网、不记录键入内容。

## 安装与使用

1. Windows 上运行 `outputs/CommandBridge-Windows.exe`。窗口显示「已启用 / ToDesk」后可以点「隐藏到托盘」。双击托盘图标查看状态，右键可暂停、继续、松开 Win 或退出。
2. 平板安装 `outputs/CommandBridge-1.3.apk`。在 LSPosed 里启用「Command 直通」，作用域只勾「系统框架」，不要勾 ToDesk 本身。首次启用或系统框架代码更新后重启平板并解锁。
3. 打开「Command 直通」查看设置。默认只有 ToDesk，左 Command 是「左 Win · 电脑中转」，右 Command 是「右 Win · 电脑中转」。改动自动保存，不用重启。刚解锁后如果状态行还在等待，打开设置页会主动刷新。
4. 蓝牙键盘切到平板通道（本机为 Cube Pocket Keyboard 3），用平板上的 ToDesk 连 Windows，点一下远端桌面。单按 Command 测开始菜单，`Command + E` 测文件资源管理器。不需要按 Fn，也不需要一直插着 USB。

### 两种发送方式

- **电脑中转**：适合不能直接传 Meta 的客户端。平板把左右 Command 换成 F10 前缀 + F11 / F12，Windows 端还原成左右 Win。必须同时运行 Windows 端程序，并且先开程序再操作，避免中转按键被前台软件处理。
- **原键直通**：把原始 Meta 交给客户端，适合自己能转发 Win 的远控软件。「按键测试」页只检查平板能否分发 Meta，不连接 Windows。
- 「选择应用」可以给其他应用单独配置，点单条规则可改键、屏蔽或删除，同类普通键与修饰键之间可互换。组合键实际能不能生效取决于对应客户端，新应用都要单独测。

### 注意事项

- Windows 端识别的是 F10 按住后 240 毫秒内的 F11 / F12，无法分辨这组按键是不是本地键盘按的。普通 F11、F12 保留原功能，单按 F10 最多延迟约 240 毫秒。需要用这两组本地快捷键时，先在托盘暂停。
- 切换窗口、断开远控或暂停前请松开所有按键。远端丢了抬起事件就在托盘点「松开 Win」，程序本身也有 12 秒自动松开保护。
- Windows 登录启动项指向当前 exe 并带 `--tray` 参数。移动 exe 后要同步更新 `%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\CommandBridge.lnk`，删掉这个快捷方式即可取消自启。
- 停用平板映射：删掉 ToDesk 规则，或在 LSPosed 里关掉模块后重启。项目没有安装 KSU 开机脚本，也没有改动系统键盘布局。

## 从源码构建

### Android

需要 JDK 17、Android SDK Platform 34、Build Tools 34.0.0，以及仅用于编译的 Xposed API 82。设置 `ANDROID_HOME`，把 `java`、`javac`、`jar`、`keytool` 放进 PATH。

```powershell
.\build.ps1 -XposedJar 'D:\path\api-82.jar'
```

- 省略 `-XposedJar` 时从当前用户的 Gradle 缓存里找 `api-82.jar`。
- 流程是 `aapt2 compile` → `aapt2 link` → `javac -source 8 -target 8` → `jar` → `d8 --min-api 30` → `jar uf classes.dex` → `zipalign` → `keytool` 自签 → `apksigner sign` / `verify`。
- 产物输出到脚本上一级的 `build` 目录（默认 `..\build\CommandBridge.apk`）。首次构建会生成 `local.p12` 与 `signing.local`，**这两个文件要自己保管，不在仓库里**。不同签名的安装包不能覆盖安装，重装后要重新确认 LSPosed 作用域。

### Windows

```powershell
.\windows\build.ps1 -Output "$PWD\CommandBridge-Windows.exe"
```

用系统的 `csc.exe`（`%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\`）编译 `/target:winexe`，不需要装 Visual Studio。

### 规则单元测试

规则引擎不依赖 Android，可以直接在桌面 JVM 上跑：

```powershell
javac -encoding UTF-8 -d ..\build src\io\local\commandbridge\Rules.java tests\RulesTest.java
java -cp ..\build io.local.commandbridge.RulesTest
```

用例覆盖默认规则解析与回写、屏蔽 / 改写 / 放行三个分支、八个修饰键两两互转的 metaState 重写、键码到 scan code 的映射、非法规则的丢弃，共 82 项检查。

## 产物

| 文件 | 大小 | 说明 |
| --- | --- | --- |
| `outputs/CommandBridge-1.3.apk` | 29 KB | 签名后的模块，versionCode 4 |
| `outputs/CommandBridge-Windows.exe` | 13 KB | Windows 中转程序 |
| `outputs/CommandBridge-1.3-source.zip` | 23 KB | 1.3 源码快照 |

体积能压到这么小，是因为只用平台 API，没有引入 AndroidX、Kotlin 或任何运行时框架。

## 隐私与安全

- Android 清单里只有 `RECEIVE_BOOT_COMPLETED` 一个权限，**没有 `INTERNET`**，模块无法联网。
- 不记录键入内容。Xposed 日志只写规则加载结果和「首个中转键被接受」这类状态，不含键值序列。
- ContentProvider 虽然 `exported`，但 `call()` 里按调用 uid 和包名过滤：system 拿全量，普通应用只能读自己那一条。
- 规则字符串上限 32 KB，包名走白名单正则，规则自身包名被拒绝。
- Windows 端不落盘、不联网，注入事件带固定 `dwExtraInfo` 标记，钩子只处理三个功能键。
- 模块作用域只有 `android`，不注入 ToDesk 进程。除了减少影响面，还有现实原因：ToDesk 带反外挂检测，勾选它的 LSPosed 作用域会导致它启动失败。

## 已知限制

1. 需要 root + LSPosed。改的是 system_server，系统升级、换签名或换 ROM 都要重装并复测。
2. 只在主用户的普通应用窗口（`layoutParamsType` 1…99）内生效。系统对话框、输入法候选栏、锁屏、通知栏下拉都不处理。
3. 中转占用本地 F10 + F11、F10 + F12 两组组合键，单按 F10 最多延迟 240 毫秒；Windows 端也分不清这组键来自本地还是远端。
4. 键码表是白名单，未收录的键（部分多媒体键、厂商自定义键）沿用系统行为。
5. ColorOS 的系统级映射在模块接管之前仍会响应，只有在命中规则的窗口里才会被拦下。
6. 远控客户端能否转发 F11 / F12 取决于它的实现，换客户端要重新测。
7. 只按包名匹配主用户下的普通应用，工作资料、多用户、共享 UID 的应用不支持。
8. 没有实现 KSU 开机脚本，也没有改键盘布局文件。

## 版本演进

| 版本 | versionCode | 变化 |
| --- | --- | --- |
| 1.0 | 1 | 首版：LSPosed 系统框架模块、按应用规则映射、按键测试页 |
| 1.1-test | 2 | 探针版：加客户端直通验证页，用来确认平板上到底有没有收到 Meta |
| 1.2 | 3 | 引入「电脑中转」（1001 / 1002）与 Windows 端中转程序，解决客户端不转发 Win 的问题 |
| 1.3 | 4 | 开机与更新后自动重载规则（BootRefresh + 1 bit 状态标记），加载失败改为退避重试；Windows 端支持 `--tray` 登录自启、托盘菜单补全、首个中转键写日志 |

## 仓库结构

```
├─ AndroidManifest.xml        模块清单（versionCode 4 / 1.3）
├─ build.ps1                  Android 构建脚本
├─ src/io/local/commandbridge/
│   ├─ Hook.java              系统框架拦截、规则匹配、按键注入
│   ├─ Rules.java             规则解析 / 编码 / metaState 重写（可在 JVM 上测）
│   ├─ ConfigProvider.java    规则 ContentProvider 与回执
│   ├─ BootRefresh.java       开机与更新后重载、1 bit 预设标记
│   ├─ MainActivity.java      设置界面
│   ├─ TestActivity.java      按键测试页
│   └─ Panel.java             界面基类
├─ tests/RulesTest.java       规则单元测试（82 项检查）
├─ res/ assets/               图标、主题、xposed_init
├─ windows/                   Windows 端 C# 源码与构建脚本
├─ outputs/                   APK、EXE、源码快照
└─ history/                   开发过程中的全部中间文件
```

`history/` 保留了每个阶段的完整源码快照（`project` = 1.0、`probe` = 1.1-test、`release` = 1.2、`stable` 与 `verify-release` = 1.3）、`build` 下的构建中间产物、`framework` 与 `services` 下的框架类查询结果，以及调试期间用的 adb 辅助脚本。唯一没有上传的是 `build/stubs`，那是从 `android.jar` 解包出来的平台桩代码和资源（13,598 个文件、44 MB），属于 Google 的 SDK 组件，不适合在公开仓库里再分发，构建时重新解包即可。

## 参考

功能设计参考了以下项目的思路，代码为独立实现，不包含它们的二进制或源码：

- [himlijnn/oplus_keyboard_free](https://github.com/himlijnn/oplus_keyboard_free)
- [LazuliKao/RemoteMate](https://github.com/LazuliKao/RemoteMate)
- [KeyEvent 参考](https://developer.android.com/reference/android/view/KeyEvent)
- [PhoneWindowManager（android15-release）](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android15-release/services/core/java/com/android/server/policy/PhoneWindowManager.java)

## 免责声明

项目修改的是 Android 系统框架的按键分发逻辑，仅用于自己设备的输入习惯调整。刷机、模块与本机不匹配、系统升级后未复测都可能造成按键行为异常，风险由使用者自行承担。
