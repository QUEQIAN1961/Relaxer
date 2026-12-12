# Relaxer Android预览版

本地与在线音乐播放器，包名`io.github.queqian1961.relaxer`，版本`0.2.7-android.4`（20704）。最低Android 8.0（API 26），目标Android 15（API 35）。沿用项目GPL-3.0-only许可和Relaxer图标。

## 使用

第一次打开时，点首页的“导入音乐”或右上角加号，在系统文件选择器中选择音频，长按可多选。应用只持有选中文档的读取授权，文件移动或授权撤销后需重新选择。

| 底部入口 | 常用操作 |
|---|---|
| 首页 | 导入后可随机播放整座曲库，也可以从分类入口和最近播放继续听歌。右上角时钟打开播放记录 |
| 发现 | 网易云音乐公开推荐、榜单与歌单。点顶部放大镜展开搜索，红色图标表示当前音源。部分歌曲仅能在平台查看 |
| 曲库 | 按歌曲、专辑或歌手浏览。歌曲列表支持按导入顺序或歌名排序，“播放全部”从当前列表的第一首开始 |
| 喜欢 | 点歌曲或播放页的爱心添加或取消收藏，可连续播放已收藏的歌曲 |
| 设置 | 定时暂停、均衡器、MIDI音色库、记忆进度、动效、歌词常亮、许可 |

首页、曲库和喜欢页的顶部放大镜用于搜索本地歌曲、歌手与专辑。发现页通过HTTPS加载公开内容，提交在线搜索后发送关键词。在线队列只在本次会话有效，可在队列面板回到上次的本地播放。

选歌后，迷你播放器会出现在底部导航上方。横屏时两者并排显示。轻点或上滑曲名可展开播放页，下滑封面可收起。左右滑动封面或迷你播放器曲名可以切歌。点队列图标可查看接下来的歌曲，点其中一首会跳转播放，下滑弹层标题可以关闭。

点封面或“歌词”切换到歌词页。可关联4MiB以内的LRC或文本歌词，点带时间戳的歌词跳转。长按曲目或点右侧菜单，还可设置下一首、加入队尾或移除歌曲。移除会保留手机中的音频原件。

播放时可以在系统媒体控件中切歌和暂停。进度通常每5秒保存一次，切换和暂停时也会保存。

## 界面实现和学习资料

本版用Android原生View实现。`MainActivity.java`里的`buildDock()`负责五个入口，`buildMini()`和`buildDetails()`共用同一个播放服务。`MusicArtwork.java`用Canvas绘制首页插画和缺少封面时的默认图。歌曲有内嵌封面时优先使用，播放页背景随封面配色变化。

- [Material底部导航指南](https://github.com/material-components/material-components-android/blob/master/docs/components/BottomNavigation.md)讲解底部入口、图标和选中状态。
- Retro Music的[播放面板布局](https://github.com/RetroMusicPlayer/RetroMusicPlayer/blob/dev/app/src/main/res/layout/sliding_music_panel_layout.xml)和[迷你播放器布局](https://github.com/RetroMusicPlayer/RetroMusicPlayer/blob/dev/app/src/main/res/layout/fragment_mini_player.xml)展示了浏览页面和常驻播放控制的组织方式。
- [Google Jetcaster示例](https://github.com/android/compose-samples/blob/main/Jetcaster/README.md)可用于学习从媒体封面提取配色。Relaxer保留原生Java工程，没有引入Compose依赖。

## 与桌面版的对应关系

- `PlayQueue.java`从`src/domain/queue.cpp`移植顺序、列表循环、单曲循环、随机播放，保留手动切歌、回退、指定下一首和队列预览的语义。
- `Lyrics.java`移植`src/lyrics.cpp`中的时间戳、偏移、多时间戳、普通歌词、双语及纯音乐识别。Java测试对照桌面测试样例。
- `MusicLibrary.java`管理SQLite和文档授权。数据库独立于桌面版，按文档URI去重。近期播放只按每首歌的最后播放时间排序。
- `PlayerService.java`用Android MediaPlayer、MediaSession和前台服务处理播放、音频焦点、媒体按键和输出设备断开。支持的本地格式取决于设备解码器。
- 桌面版多平台登录、下载、视频、自定义歌单、桌面资料迁移、VST3和AI翻译仍未移植。

## 音频设置

均衡器有7个预设和10段手动调节，范围±12dB。Android 9及以上优先使用DynamicsProcessing，不可用时映射至系统Equalizer。自动预留余量按最高增益衰减输入。实际效果依赖设备。

在设置的MIDI音色页导入MID或MIDI。内置GeneralUser GS 2.0.3，可校验后替换一份自定义SF2或SF3（上限256MiB），点当前音色切换。混响、合唱、速度和复音数在下次合成生效，也能手动重新合成。FluidSynth在后台将标准MIDI文件合成为匿名临时WAV，输入上限8MiB，合成时长上限30分钟，每分钟约需10MiB临时空间。长曲首次播放会有等待。

## 构建和测试

已验证的Windows构建使用JDK 17、Android SDK Platform 35和Build Tools 35.0.0。另需将Android NDK r29的Windows版解压为输出目录下的`tooling/android-ndk-r29`，将配套的`Relaxer-Android-midi-inputs.zip`解压到该输出目录。其中包含FluidSynth 2.6.3官方Android 24压缩包和GeneralUser GS 2.0.3音色库，哈希及路径见`prepare-midi.ps1`。脚本会编译arm64-v8a、armeabi-v7a、x86_64、x86四种架构。进入本目录执行以下命令。

```powershell
.\tests\run-host.ps1 -JavaHome C:\Software\Java17
.\build-apk.ps1 -JavaHome C:\Software\Java17 -SdkRoot D:\Android\Sdk -Workspace D:\RelaxerOutput
```

构建脚本直接调用Android SDK工具，输出`Relaxer-Android-preview.apk`。首次构建会在输出目录的`tooling`下创建本地调试签名密钥，供后续测试覆盖安装使用。请勿用于正式发布。Android Studio可用本目录的Gradle工程，AGP 8.7.3搭配Gradle 8.9及JDK 17，未附Gradle Wrapper。使用Gradle前先运行`prepare-midi.ps1 -Workspace D:\RelaxerOutput`。此次交付使用PowerShell脚本构建。

## 复验

在独立设备上导入三首短音频，为其中一首关联LRC。验证歌词定位、暂停后重启、后台媒体键、指定下一首、顺序结束与循环播放、收藏和移除。移除后核对源文件仍存在。使用模拟器时，播放进度和媒体会话只能证明播放链路已运行，声音质量应由真实设备验收。
