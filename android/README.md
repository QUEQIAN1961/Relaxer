# Relaxer Android预览版

本地与在线音乐播放器，包名`io.github.queqian1961.relaxer`，版本`0.2.7-android.9`（20709）。最低Android 8.0（API 26），目标Android 15（API 35）。沿用项目GPL-3.0-only许可和Relaxer图标。

## 使用

点首页或曲库右上角的加号，或点侧栏的“导入音乐”。

- 选择歌曲时，长按第一首进入多选，再点选其他歌曲，最后点系统的“选择”或“打开”。
- 选择“导入文件夹”后，进入存放音乐的目录，点“使用此文件夹”并授权。应用会扫描子文件夹，跳过非音频文件，报告新增、已有与无法读取的数量。Android可能限制选择存储根目录或整个下载目录，此时请选择其中的音乐子目录。
- 导入保留原文件，只取得所选文档或文件夹的读取权限。同一文档提供方下的同一文件可从单曲和文件夹入口重复选择。文件移动或授权撤销后需重新选择。文件夹不会持续监控，有新歌时重新导入即可。

| 底部入口 | 常用操作 |
|---|---|
| 首页 | 只显示今天的日期、星期和一句中英对照短句。“今日随听”和“推荐歌单”可分别换一批 |
| 发现 | 浏览当前平台的推荐歌单和榜单。切榜时推荐区和按钮保持在当前滚动位置。点顶部放大镜展开在线搜索 |
| 曲库 | 按歌曲、专辑或歌手浏览。歌曲列表支持按导入顺序或歌名排序，“播放全部”从当前列表的第一首开始 |
| 歌单 | 原收藏保留在“我喜欢”。可新建、重命名、编辑和删除自建歌单，或打开已收藏的在线歌单 |

在四个主页面点左上角菜单，或从左边缘向右滑，打开音乐平台、设置、定时关闭、均衡器、MIDI音色、随机播放曲库、最近播放和导入音乐。向左滑、轻点遮罩或按返回键关闭。首页、曲库和歌单的放大镜搜索本地歌曲、歌手与专辑。

## 音乐平台

1. 轻点首页、发现页或在线搜索框里的平台图标，点平台名称切换网易云音乐或QQ音乐。长按图标直接切到另一个平台。应用记住上次选择。切换后保留正在播放的队列，在可见搜索页会把已提交的关键词发给新平台重新搜索。
2. 在“音乐平台”里点对应的“登录”。用网易云音乐App或手机QQ扫码后确认。网易云采用与Relaxer电脑版相同的扫码接口，可能显示电脑端登录，请只确认自己刚发起的请求。单设备可截屏，保留登录弹窗，切到对应App的扫一扫，从相册识别后返回Relaxer。相册识别能力取决于平台客户端。窗口允许系统截图和录屏，请勿分享登录二维码，使用后及时删除截图。过期可刷新，关闭弹层会取消本次等待。
3. 每个平台的登录会话独立保存。账号验证通过后使用Android Keystore密钥和AES-GCM在本机加密。点“账号”可查看状态、读取“我的云端歌单”、重新登录或退出。退出会清除本设备上该平台的会话及该平台的在线播放队列。平台权限、地域及歌曲版权会影响可播放范围，无法取得完整音源时可前往平台查看。
4. 在线歌单详情中的爱心把歌单名称、平台、编号和封面链接保存在本机，方便从“歌单”重开，不改动平台上的收藏。在线歌单目前最多展示前40首。在线队列只在本次会话有效，可在队列面板回到上次的本地播放。

首页默认优先从本机曲库抽取3首歌曲。曲库为空时从当前平台获取歌曲，可用本地歌单少于3张时也会从当前平台补充歌单。可在设置中关闭“首页在线推荐”。日期和短句由本机生成。应用通过HTTPS向平台请求在线内容，不上传本地曲库。

## 播放

选歌后，迷你播放器会出现在底部导航上方。横屏时两者并排显示。轻点或上滑曲名可展开播放页，下滑封面可收起。左右滑动封面或迷你播放器曲名可以切歌。点队列图标可查看接下来的歌曲，点其中一首会跳转播放，下滑弹层标题可以关闭。

点“播放队列”标题右边的“多选”，勾选歌曲或点“全选”，再点“移除”。当前歌曲保留，每首待播歌曲只列一次。按返回键或点“取消”退出多选。

向左滑动歌曲，再点快捷按钮。向右滑动可收起，滑到底也不会自动移除。

| 位置 | 左滑操作 | 移除范围 |
|---|---|---|
| 本地曲库、今日随听中的本地歌曲 | 下一首、加歌单、移除 | 确认后从曲库移除，保留手机里的原文件 |
| 自建歌单、我喜欢 | 下一首、加歌单、移出歌单或取消喜欢 | 只影响这张歌单或喜欢状态 |
| 播放队列 | 下一首、移除 | 只影响当前播放队列，保留曲库和歌单 |

点封面或“歌词”切换到歌词页。可关联4MiB以内的LRC或文本歌词，点带时间戳的歌词跳转。长按曲目或点右侧菜单，还可设置下一首、加入队尾或移除歌曲。

播放时可以在系统媒体控件中切歌和暂停。进度通常每5秒保存一次，切换和暂停时也会保存。

网易云登录后通过同一套EAPI申请标准音质播放地址。播放前先检查音频服务器能否返回数据，缓存地址失效时重新申请一次。服务器拒绝时显示HTTP状态码。平台未提供完整播放权限的歌曲仍受原有授权限制。

## 界面实现和学习资料

本版用Android原生View实现。`MainActivity.java`里的`buildDock()`负责四个入口，`SideMenu.java`负责侧栏，`PlatformPanel.java`负责平台选择和登录。`buildMini()`和`buildDetails()`共用同一个播放服务。`MusicArtwork.java`用Canvas绘制首页插画和缺少封面时的默认图。歌曲有内嵌封面时优先使用，播放页背景随封面配色变化。

- [Material底部导航指南](https://github.com/material-components/material-components-android/blob/master/docs/components/BottomNavigation.md)讲解底部入口、图标和选中状态。
- Retro Music的[播放面板布局](https://github.com/RetroMusicPlayer/RetroMusicPlayer/blob/dev/app/src/main/res/layout/sliding_music_panel_layout.xml)和[迷你播放器布局](https://github.com/RetroMusicPlayer/RetroMusicPlayer/blob/dev/app/src/main/res/layout/fragment_mini_player.xml)展示了浏览页面和常驻播放控制的组织方式。
- [Google Jetcaster示例](https://github.com/android/compose-samples/blob/main/Jetcaster/README.md)可用于学习从媒体封面提取配色。Relaxer保留原生Java工程，没有引入Compose依赖。

## 与桌面版的对应关系

- `PlayQueue.java`从`src/domain/queue.cpp`移植顺序、列表循环、单曲循环、随机播放，保留手动切歌、回退、指定下一首和队列预览的语义。
- `Lyrics.java`移植`src/lyrics.cpp`中的时间戳、偏移、多时间戳、普通歌词、双语及纯音乐识别。Java测试对照桌面测试样例。
- `MusicLibrary.java`管理SQLite和文档授权。数据库独立于桌面版，按文档URI去重。近期播放只按每首歌的最后播放时间排序。
- `PlayerService.java`用Android MediaPlayer、MediaSession和前台服务处理播放、音频焦点、媒体按键和输出设备断开。支持的本地格式取决于设备解码器。
- `NeteaseApi.java`沿用电脑版的EAPI扫码流程，每次安装在本机随机生成一个标识。登录状态查询和账号读取遇到临时网络错误时最多再试两次。平台明确拒绝时直接显示错误码。8821表示此次扫码遭到拒绝。只有收到有效会话并验证账号后才会保存登录。网易云登录二维码复用仓库中的Project Nayuki QR Code generator（MIT），许可随APK提供。下载、视频、桌面资料迁移、VST3和AI翻译仍未移植。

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

构建后可用`tests/run-session.ps1`在模拟器上临时安装独立测试包，跨进程验证合成会话的加密、还原、平台隔离和清除。默认使用ADB端口5041和emulator-5576，可传入`-AdbPort`及`-Serial`。加上`-Live`会向两家平台分别请求二维码并验证等待扫码状态，不会替用户确认登录。脚本结束后卸载独立测试包。

在独立设备上导入三首短音频，为其中一首关联LRC。验证歌词定位、暂停后重启、后台媒体键、指定下一首、顺序结束与循环播放、收藏和移除。移除后核对源文件仍存在。使用模拟器时，播放进度和媒体会话只能证明播放链路已运行，声音质量应由真实设备验收。
