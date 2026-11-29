# Relaxer V0.2.7-GA

正式版：[下载 V0.2.7-GA](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.7-GA) · [更新说明](docs/releases/v0.2.7-GA/RELEASE-NOTES.md) · [引用与致谢](REFERENCES.md)。

**简体中文** · [English](README.en.md)

Relaxer 是使用 C++17、Qt 6 和 QML 开发的 Windows 本地音乐播放器，提供音乐库、歌单、播放队列、滚动歌词和可自定义的外观。

V0.2.6-GA-r2 新增汽水、酷狗与哔哩哔哩接入、本地视频、混合播放队列、分P选择、视频只音频模式与播放历史。完善侧栏、设置、进度和启动页面记忆，优化前后台图片缓存与动画切换。MIDI 使用开源 FluidSynth。

![Relaxer 主界面](docs/images/relaxer-v0.2.1.png)

## 下载与使用

Windows x64 便携包名称为 `Relaxer-V0.2.7-GA-Win64.zip`。完整解压到新的可写文件夹，双击根目录 **`Relaxer.exe`**。运行包自带依赖，不需要 Qt、编译环境或源码准备入口。不要在压缩包预览中运行，也不要单独取出 EXE。

默认 QML 界面。兼容界面可运行 `Relaxer.exe --widgets`。使用 `Relaxer.exe --experimental-vst3` 启用 VST3 效果链预览。资料默认位于同级 `data/`，也可用 `Relaxer.exe --data "绝对资料目录"` 指定。日常本地播放可离线使用；在线歌词和可选翻译需要网络，凭据与付费请求由用户选择和确认。

升级前完全退出旧版并备份整个 `data/`。在新目录完整解压，用资料副本先验证；不要混装 runtime，不要让两个版本同时写一份资料。程序不自动迁移、删除或合并旧资料。

## 已公开的 V0.2.6-GA-r2

正常窗口支持窄列表；迷你播放器复用同一窗口，支持 `Ctrl+Shift+M`、可配置的全局快捷键、拖拽展开和回弹。迷你播放时显示原文及可用译文，长句在换句前滚动展示；暂停时恢复歌曲信息。详细说明见 [V0.2.6-GA-r2 更新日志](docs/releases/v0.2.6-GA-r2/RELEASE-NOTES.md)。历史日志和版本说明保留于 `resources/changelog.json` 与 `docs/releases/`。

|历史公开版本|下载与说明|
|---|---|
|0.2.5-GA|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.5-GA)|
|0.2.3-GA|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.3-GA)|
|0.2.2-GA|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.2-GA)|
|0.2.1-GA|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.1-GA)|
|0.2.1|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.1)|
|0.2.0-GA|[Release](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.0-GA)|
|0.2.0-rc2|[历史预发行版](https://github.com/QUEQIAN1961/Relaxer/releases/tag/v0.2.0-rc2)|


V0.2.6-GA-r2 的 MIDI 使用开源 FluidSynth 与 GeneralUser GS。准备命令为 `python scripts/prepare-midi-runtime.py`，来源、构建及许可见 [MIDI-BASS.md](docs/MIDI-BASS.md)。

## 校验与源码

应用源码附件为 `Relaxer-V0.2.7-GA-Source.zip`；基础第三方源码沿用正式 V0.2.2-GA 的既有附件；MIDI 与修改版 FFmpeg 的对应源码、配置和补丁随本版分别提供。程序保留原有启动完整性校验，GitHub 自动 Source code 归档不是可运行播放器。

构建环境为 Windows、MSYS2 UCRT64、C++17、CMake/Ninja、版本匹配的 Qt 6 Core/Gui/Widgets/Sql/Multimedia/Svg/Network/Qml/Quick/QuickControls2；测试另需 Qt Test。使用发行提交的完整源：

```powershell
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_PREFIX_PATH=C:/msys64/ucrt64
cmake --build build --parallel
```

Declarative 位于单独前缀时设置 `QT_ADDITIONAL_PACKAGES_PREFIX_PATH` 或相应 Qt6 包目录。应用、QML DLL 与根便携入口须从同一源码身份构建，普通包不包含 `RelaxerStart.exe`，源码也不附带旧预编译启动器。开发运行可设置 `RELAXER_BUILD_DIR` 和 `RELAXER_QT_PREFIX` 后使用 `scripts/prepare-windows-launch.cmd`；锁检查工具按需从源码构建。构建与材料组装方法见 [BUILD-AND-SOURCE.md](docs/releases/v0.2.7-GA/BUILD-AND-SOURCE.md)。

项目自有代码采用 [GPL-3.0-only](LICENSE)。Qt、FFmpeg、OpenCC 和其他组件保留原授权和声明；见 [第三方说明](THIRD_PARTY_NOTICES.md)、运行包许可证目录及配套对应源码。软件许可不授权外部音乐、封面、歌词或服务内容。

反馈请附版本、Windows 环境和脱敏复现步骤；不要提交凭据、真实音乐或个人数据库。
