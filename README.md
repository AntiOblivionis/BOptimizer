# BOptimizer

面向哔哩哔哩 Android 客户端的轻量 LSPosed 模块，界面内置两个独立开关，无后台服务、无网络权限：

1. **阻止 10 秒 `smaps` 监控掉帧**：拦截 `CpuAndMemoryMonitor` 轮询与 `Debug.getMemoryInfo()`，消除每 10 秒全量扫描 `/proc/<pid>/smaps` 引起的视频周期性掉帧卡顿。技术原理与实测排查见文章：[哔哩哔哩内存扫描掉帧分析](https://tgwgroup.ltd/2026/12/07/bilibili-ramkiller/)。
2. **拦截系统媒体控制中心会话**：阻止 B 站注册 `MediaSession` / `MediaStyle`，不再弹出系统媒体控制卡片，且不影响与其他应用同时播放。

安装后在 LSPosed 中启用模块、勾选 B 站客户端（如 `tv.danmaku.bili`），打开 **BOptimizer** 按需切换开关，然后强杀重启 B 站即可生效。

## 支持项目

如果 BOptimizer 对你有帮助，欢迎自愿[打赏支持作者](https://tgwgroup.ltd/2025/10/19/support-me/)，感谢你的支持！

## 开源协议

本项目采用 **[MIT License](LICENSE)**。

Copyright © 2026 AntiOblivionis.
