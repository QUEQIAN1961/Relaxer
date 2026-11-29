# Relaxer

**简体中文** · [English](README.en.md)

Relaxer 是一款 Windows 音乐播放器。你可以离线整理本地资料库，把本地和在线歌曲加入同一队列，也可以为不同耳机和听歌场景保存音效与外观。

[下载 V0.2.7-GA（Windows x64）](https://github.com/QUEQIAN1961/Relaxer/releases/download/v0.2.7-GA/Relaxer-V0.2.7-GA-Win64.zip) · [版本更新](docs/releases/v0.2.7-GA/RELEASE-NOTES.md) · [历史版本](https://github.com/QUEQIAN1961/Relaxer/releases)

![Relaxer V0.2.7-GA 的浅色歌单页，包含封面、播放统计和下一首预览](docs/images/relaxer-v0.2.7-library.png)

## 特色功能

- **本地资料库与混合队列** · 导入本地音乐、创建歌单、收藏歌曲，把本地和在线歌曲排在一起。「下一首」支持多选编辑。个人页能查看本地和云端的最近播放、最多播放及累计时长。
- **同步歌词与迷你播放器** · 展开播放时可以用歌曲封面作背景，歌词随进度滚动，支持显示译文和调整时间偏移。用默认快捷键 `Ctrl+Shift+M` 切换到迷你播放器，桌面上仍能看到当前歌词和播放控件。
- **参数均衡器、VST3 和 MIDI** · 用参数均衡器调节频率响应并保存预设。VST3 预览支持在本地立体声播放时串联兼容插件、调整顺序和旁路单个插件或整条链。MIDI 可导入 SF2、SF3 音色库，并调节混响、合唱和最大复音数。
- **在线音乐、视频与下载** · 发现页接入网易云音乐、QQ 音乐、酷狗、汽水音乐和哔哩哔哩。支持的平台可回退到可用音质，或播放平台提供的试听片段。网易云视频歌单可固定到侧栏，收起视频画面时音轨可以继续播放。视频可下载为纯音频或音视频，下载完成后可自动入库。设置中也可以单独转换受支持的私有音频格式。
- **宽窄布局与自定义外观** · 宽窗保留完整侧栏，窄窗适合贴在屏幕边上。调色盘和图片主题可以分别保存浅色、深色配置，并随系统切换。侧栏和云端曲目、歌单的标记样式也可以单独调整。

<p>
  <a href="docs/images/relaxer-v0.2.7-lyrics.png"><img src="docs/images/relaxer-v0.2.7-lyrics.png" width="535" alt="展开播放界面，左侧显示封面，右侧显示同步歌词"></a>
  <a href="docs/images/relaxer-v0.2.7-narrow.png"><img src="docs/images/relaxer-v0.2.7-narrow.png" width="236" alt="深色窄窗中的个人页与播放记录"></a>
</p>

截图采自 V0.2.7-GA 界面，使用演示曲目、封面和歌词。

## 下载与使用

完整解压 Windows x64 便携包到可写目录，双击根目录的 **`Relaxer.exe`**。便携包已包含运行依赖。

- 用 `Relaxer.exe --experimental-vst3` 启用 VST3 效果链预览，或用 `Relaxer.exe --widgets` 打开兼容界面。
- 播放资料默认保存在同级 `data/`。也可用 `Relaxer.exe --data "资料目录的绝对路径"` 指定位置。
- 升级时先退出旧版并备份 `data/`，将新版完整解压到独立目录。

## 构建与许可

项目使用 C++17、Qt 6、QML 和 FFmpeg。Windows 构建使用 MSYS2 UCRT64、CMake 和 Ninja。请按 [构建与源码说明](docs/releases/v0.2.7-GA/BUILD-AND-SOURCE.md) 准备匹配的依赖。

```powershell
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_PREFIX_PATH=C:/msys64/ucrt64
cmake --build build --parallel
```

开发运行可设置 `RELAXER_BUILD_DIR` 和 `RELAXER_QT_PREFIX`，再执行 `scripts/prepare-windows-launch.cmd`。更多开发入口见 [仓库目录说明](docs/REPOSITORY-LAYOUT.md)。

项目自有代码采用 [GPL-3.0-only](LICENSE)。第三方依赖的许可、来源及对应源码见 [第三方说明](THIRD_PARTY_NOTICES.md) 和 [引用与致谢](REFERENCES.md)。
