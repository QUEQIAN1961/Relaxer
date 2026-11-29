# Relaxer V0.2.7-GA 构建与源码

应用使用 Windows x64、MSYS2 UCRT64、GCC 16.2.0、Qt 6.11.2 和 Ninja Release。构建启用 QML，使用与运行时清单匹配的 FluidSynth、MSYS2 libsndfile 及编解码库、修补版 FFmpeg 和 Qt FFmpeg 音频处理模块。便携包的 `BUILD-IDENTITY.json` 记录提交、源码指纹和核心二进制哈希。

应用源码、MIDI、FFmpeg 和 Qt Multimedia 对应源码分别随发行附件提供。基础运行依赖的源码见 [V0.2.2-GA 第三方源码附件](https://github.com/QUEQIAN1961/Relaxer/releases/download/v0.2.2-GA/Relaxer-V0.2.2-GA-Third-Party-Source.zip)。构建与打包入口分别为仓库根目录的 `CMakeLists.txt` 和 `scripts/package-rc.py`。

VST3 仍为预览功能，运行 `Relaxer.exe --experimental-vst3` 启用。宿主由 MSVC x64 和 Steinberg VST 3 SDK 3.8.1 build 84 单独构建。对应宿主代码、构建方法及 SDK 来源见 [VST3 构建说明](../../../src/audio/vst3/README.md)。SDK 的 MIT 许可随便携包提供。测试插件从同版应用源码构建。
