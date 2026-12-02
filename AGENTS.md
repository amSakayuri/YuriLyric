# YuriLyric 开发指南

YuriLyric 是基于 Kotlin Multiplatform 和 Compose Multiplatform 的音乐播放器。当前只开发、验证和交付 Windows 桌面版。

## 开发原则

- 优先控制安装体积、启动时间和常驻资源占用。新增依赖和抽象应服务于当前功能，涉及打包或启动的改动应关注相应成本。
- 保持界面简洁，让播放、暂停和切换等常用操作容易找到，当前播放状态清晰可见。
- 延用现有模块结构。根据实际功能需求决定播放引擎、媒体格式和存储方案。

## 模块职责

- `shared/src/commonMain` 放置跨平台界面、资源和业务逻辑。
- `shared/src/jvmMain` 放置依赖 JVM 的实现，包括共享代码所需的平台接口实现。
- `desktopApp` 管理桌面入口、窗口配置和桌面打包。

## Windows 开发与验证

在仓库根目录的 PowerShell 中运行以下命令。

| 命令 | 用途 |
| --- | --- |
| `.\gradlew.bat check` | 运行项目检查和已配置的测试 |
| `.\gradlew.bat :desktopApp:run` | 启动桌面应用 |

涉及窗口或播放行为的改动，应在 Windows 上启动应用并实测受影响的操作流程。
