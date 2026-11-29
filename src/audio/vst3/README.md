# Relaxer VST3 preview

Build the main project with its existing Windows UCRT64 configuration and
`RELAXER_ENABLE_QML=ON`. From an x64 Visual Studio Developer Command Prompt
in the source root, configure and build the host separately.

```powershell
cmake -S src/audio/vst3 -B build-vst3 -G Ninja -DCMAKE_BUILD_TYPE=Release -DRELAXER_VST3_SDK_DIR=C:/path/to/vst3sdk -DRELAXER_VST3_BUILD_TEST_PLUGIN=ON
cmake --build build-vst3
```

Use Steinberg VST 3 SDK 3.8.1 build 84. The test option builds
`RelaxerHalfGain.vst3` and `RelaxerClipper.vst3`. They start with a gain
of 0.5 and a clipping threshold of 0.2 respectively, and provide a small
native editor for testing parameter changes.

Copy `RelaxerVst3Host.dll` beside the main `Relaxer.exe` and launch with
`--ui qml --experimental-vst3`. In **Settings → Playback → VST3 Effects
Chain**, add a plug-in file or bundle. The chain processes local stereo
tracks from top to bottom. Use the move controls to reorder effects and
PEQ, **Edit** to open a plug-in's native editor, and **Bypass** or **Unload**
to take that effect out of playback.

Save a named chain to keep its order, bypass settings and plug-in state.
The last selected saved chain restores on startup. PEQ settings still follow
the player's existing track, playlist and global settings. A saved slot whose
plug-in is unavailable stays in the list and is bypassed.

Plug-ins load in the player process. Active effects require stereo main buses,
32-bit processing and zero reported latency. An error returned by an effect
falls back to that effect's input. A native plug-in fault or hang can affect
playback and the application.

Keep the SDK MIT license with the standalone host and any SDK-based fixture
that you distribute. Obtain the SDK from Steinberg.
[VST 3 SDK 3.8.1](https://steinbergmedia.github.io/vst3_dev_portal/pages/Versions/Version%2B3.8.1.html)
