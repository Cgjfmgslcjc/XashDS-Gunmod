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

**重要实现说明：** Android SAF 返回的是 `content://` URI，不保证存在可供原生引擎直接使用的 POSIX 文件路径。当前应用保存持久化目录授权；引擎集成必须为 Xash3D 文件系统提供 SAF 访问适配，或使用经过验证的真实文件路径。不能把 URI 字符串直接当作引擎的游戏目录。

## 当前状态

- Android 管理界面、目录授权/浏览器、前台服务骨架已建立。
- JNI Dedicated Runtime 桥接层已加入：在独立 native 线程运行 `Host_Main`，通过线程安全的引擎命令请求退出；不会从 Java 服务线程直接调用 `Host_ExitInMain`。
- CI 使用固定版本 Xash3D FWGS 构建 Dedicated ARM64 共享引擎，并将 `libxash_ded.so`、`libfilesystem_stdio.so` 及 JNI 管理桥接库放入 APK。
- CI 同时使用固定版本的 Gunmod 移植仓库构建 `libhl_android_arm64.so`，只将服务端游戏库复制进 APK；Featureful 客户端库不会被复制或打包。
- 原生启动桥接层已就绪，但 Java 服务尚未把资源目录转换成引擎可用的文件系统路径，因此目前还不能实际启动游戏服务器。
- SAF 到原生文件系统的适配尚未完成，因此即使引擎成功打包，也不能把当前 APK 视为可直接开服的完整版本。

## 固定上游版本

- Xash3D FWGS：`d6b54aaf6c1d8518e08404a842f3f6ee02cef3cc`
- Gunmod 移植仓库：`Cgjfmgslcjc/Gunmod-Xash3d-Featureful`，commit `6e2de3676c09575bdd667908a9dd2549852fd3d3`
- Dedicated Android 补丁：`scripts/patch_xash_dedicated.py`
- Dedicated ARM64 构建脚本：`scripts/build_xash_dedicated.py`

## 技术路线

- Android 原生 Java
- Android SDK 35，最低 Android 8.0（API 26）
- Android Foreground Service
- Android NDK / JNI
- Xash3D Dedicated Engine（仅服务端）
- Gunmod 服务端游戏库（仅服务端）

## 构建

使用 Android Studio 打开仓库根目录，等待 Gradle Sync 后构建 `app` 的 Debug APK。

GitHub Actions 的 **Android Debug APK** 工作流会构建固定版本的 Xash3D Dedicated ARM64 引擎、Gunmod 服务端游戏库和 JNI 桥接库，再构建 APK。工作流会检查 APK 中包含 Dedicated 引擎及服务端库，并拒绝客户端 `.so`。工作流成功仍不代表已完成设备端启动、资源目录访问或 Coop 联机验证。

## 上游项目

- [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs)
- [Gunmod Android 移植](https://github.com/Cgjfmgslcjc/Gunmod-Xash3d-Featureful)
- [SourceToolkit](https://github.com/Cgjfmgslcjc/SourceToolkit)（目录选择器 UI 的参考实现）

## 许可

本项目自身代码的许可将在确认后补充。Xash3D、Gunmod 及其他依赖分别遵循其上游许可。
