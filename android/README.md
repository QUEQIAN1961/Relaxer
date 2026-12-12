# Relaxer Android预览版

本地音乐播放器，包名`io.github.queqian1961.relaxer`，版本`0.2.7-android.1`。最低Android 8.0（API 26），目标Android 15（API 35）。沿用项目GPL-3.0-only许可和Relaxer图标。

## 使用

1. 点右上角加号或“导入本地音乐”。从系统文件选择器选择音频，可长按多选。应用只持有选中文档的读取授权，文件移动或授权撤销后需重新选择。
2. 轻点歌曲即可播放当前列表。爱心用于收藏，长按歌曲或点右侧菜单可设置下一首、加入队尾、关联歌词或移除曲目。移除操作保留手机上的音频原件。
3. 点底部曲名展开播放器。可导入4MiB以内的LRC或文本歌词，点击带时间戳的歌词跳转。播放时可在系统媒体控件中切歌和暂停。进度通常每5秒保存一次，切换和暂停时也会保存。

## 与桌面版的对应关系

- `PlayQueue.java`从`src/domain/queue.cpp`移植顺序、列表循环、单曲循环、随机播放，保留手动切歌、回退、指定下一首和队列预览的语义。
- `Lyrics.java`移植`src/lyrics.cpp`中的时间戳、偏移、多时间戳、普通歌词、双语及纯音乐识别。Java测试对照桌面测试样例。
- `MusicLibrary.java`管理SQLite和文档授权。数据库独立于桌面版，按文档URI去重。近期播放只按每首歌的最后播放时间排序。
- `PlayerService.java`用Android MediaPlayer、MediaSession和前台服务处理播放、音频焦点、媒体按键和输出设备断开。支持的本地格式取决于设备解码器。
- 预览版未接入平台登录、在线搜索与下载、视频、自定义歌单、桌面资料迁移、插件与合成器、参数均衡器或AI翻译。没有申请网络权限和全盘读取权限。

## 构建和测试

已验证的Windows构建使用JDK 17、Android SDK Platform 35和Build Tools 35.0.0。进入本目录运行以下命令，可按实际路径修改参数。

```powershell
.\tests\run-host.ps1 -JavaHome C:\Software\Java17
.\build-apk.ps1 -JavaHome C:\Software\Java17 -SdkRoot D:\Android\Sdk -Workspace D:\RelaxerOutput
```

构建脚本直接调用Android SDK工具，输出`Relaxer-Android-preview.apk`。首次构建会在输出目录的`tooling`下创建本地调试签名密钥，供后续测试覆盖安装使用。请勿用于正式发布。Android Studio可用本目录的Gradle工程，AGP 8.7.3搭配Gradle 8.9及JDK 17，未附Gradle Wrapper。此次交付使用PowerShell脚本构建。

## 复验

在独立设备上导入三首短音频，为其中一首关联LRC。验证歌词定位、暂停后重启、后台媒体键、指定下一首、顺序结束与循环播放、收藏和移除。移除后核对源文件仍存在。使用模拟器时，播放进度和媒体会话只能证明播放链路已运行，声音质量应由真实设备验收。
