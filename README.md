# XashDS-Gunmod

面向 Android 的 Xash3D FWGS Dedicated Server 应用，目标是为 Gunmod 移植版提供独立的服务器运行环境。

## 项目目标

- 内置 Xash3D FWGS Dedicated Server 引擎，不调用设备上另行安装的 Xash3D。
- 使用独立开发的 Android 管理界面和前台服务。
- 加载 Android 原生服务端游戏库（首要目标：ARM64 的 `libhl_android_arm64.so`）。
- 不打包、不加载客户端游戏库；玩家使用独立安装的 Xash3D / Featureful 客户端连接。
- 游戏资源由用户选择外部目录，避免将大型资源重复打包进 APK。
- 目标支持 LAN 多人游戏与 Coop。

## 资源目录

应用通过 Android 系统目录授权选择外部游戏资源目录，并提供项目内的目录浏览界面。服务器与普通游戏客户端可以指向同一份资源目录。

**重要实现说明：** Android SAF 返回的是 `content://` URI，不保证存在可供原生引擎直接使用的 POSIX 文件路径。当前应用先保存持久化目录授权；后续引擎集成必须为 Xash3D 文件系统提供 SAF 访问适配，或使用可验证的真实文件路径。不能把 URI 字符串直接当作引擎的游戏目录。

## 当前状态

当前提交建立 Android Java 工程骨架、资源目录授权/选择界面、服务器管理首页和前台服务生命周期骨架。此阶段尚未集成 Xash3D native engine，也尚未加载 Gunmod 服务端库；界面不会伪装成已经启动了真实游戏服务器。

## 技术路线

- Android 原生 Java
- Android SDK 35，最低 Android 8.0（API 26）
- Android Foreground Service
- JNI / NDK（后续接入）
- Xash3D FWGS Dedicated build（待接入并固定上游版本）

## 构建

使用 Android Studio 打开仓库根目录，等待 Gradle Sync 后构建 `app` 的 Debug APK。

也可以在 GitHub Actions 中运行 **Android Debug APK** 工作流。

## 上游项目

- [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs)
- [Gunmod Android 移植](https://github.com/Cgjfmgslcjc/Gunmod-Xash3d-Featureful)
- [SourceToolkit](https://github.com/Cgjfmgslcjc/SourceToolkit)（目录选择器 UI 的参考实现）

## 许可

本项目自身代码的许可将在确认后补充。Xash3D、Gunmod 及其他依赖分别遵循其上游许可。
