# BOptimizer

面向哔哩哔哩 Android 客户端的轻量 LSPosed 模块，界面内置两个独立开关，无后台服务、无网络权限：

1. **阻断基础状态采集**。在 `kntr.base.basicstate` 的启动入口停止主进程和子进程的监控，跳过采样、写库和定期上报，包括每 10 秒一次的 `smaps` 内存扫描。保留旧版内存扫描兜底，也适用于独立加载的 APM 插件。内存扫描的排查过程见 [哔哩哔哩内存扫描掉帧分析](https://tgwgroup.ltd/2026/12/07/bilibili-ramkiller/)。
2. **拦截系统媒体控制中心会话**：阻止 B 站注册 `MediaSession` / `MediaStyle`，不再弹出系统媒体控制卡片，且不影响与其他应用同时播放。

安装后在 LSPosed 中启用模块、勾选 B 站客户端（如 `tv.danmaku.bili`），打开 **BOptimizer** 按需切换开关，然后强杀重启 B 站即可生效。

## 支持项目

如果 BOptimizer 对你有帮助，欢迎自愿[打赏支持作者](https://tgwgroup.ltd/2025/10/19/support-me/)，感谢你的支持！

## 开源协议

本项目采用 **[MIT License](LICENSE)**。

Copyright © 2026 AntiOblivionis.
