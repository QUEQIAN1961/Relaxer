# Relaxer

[简体中文](README.md) · **English**

Relaxer is a music player for Windows. Organize a local library offline, mix local and online tracks in one queue, and save different audio and appearance settings for the way you listen.

[Download V0.2.7-GA for Windows x64](https://github.com/QUEQIAN1961/Relaxer/releases/download/v0.2.7-GA/Relaxer-V0.2.7-GA-Win64.zip) · [Release notes in Chinese](docs/releases/v0.2.7-GA/RELEASE-NOTES.md) · [All releases](https://github.com/QUEQIAN1961/Relaxer/releases)

![The Relaxer V0.2.7-GA playlist view in light mode, with cover art, play counts, and the next track](docs/images/relaxer-v0.2.7-library.png)

## Highlights

- **Local library and mixed queues.** Import music, make playlists, and favorite tracks. Queue local and online songs together, edit upcoming tracks in batches, and browse recent plays, most-played tracks, and listening time on the profile page.
- **Synced lyrics and a mini player.** The expanded player can use album art as its backdrop. Lyrics scroll with the track, with support for translations and a timing offset. Press `Ctrl+Shift+M` to switch to the mini player and keep the current lyric and playback controls within reach.
- **Parametric EQ, VST3, and MIDI.** Shape the frequency response and save EQ presets. The VST3 preview chains compatible effects for local stereo playback, with reordering and bypass controls for individual plug-ins or the entire chain. MIDI supports SF2 and SF3 soundfonts, with reverb, chorus, and polyphony controls.
- **Online music, video, and downloads.** Discover integrates NetEase Cloud Music, QQ Music, Kugou, Qishui Music, and Bilibili. Where supported, Relaxer falls back to an available quality or plays a provider-supplied preview. Pin NetEase video playlists, keep listening when the video view is collapsed, and download audio-only or audio with video. Completed downloads can be added to the library automatically. Settings also includes a converter for supported proprietary audio formats.
- **Wide and narrow layouts with custom themes.** Use the full sidebar or switch to a narrow window. Save separate light and dark palettes or image themes that follow Windows. Customize the sidebar and the badges for cloud tracks and playlists.

<p>
  <a href="docs/images/relaxer-v0.2.7-lyrics.png"><img src="docs/images/relaxer-v0.2.7-lyrics.png" width="535" alt="Expanded player with album art on the left and synced lyrics on the right"></a>
  <a href="docs/images/relaxer-v0.2.7-narrow.png"><img src="docs/images/relaxer-v0.2.7-narrow.png" width="236" alt="Profile and listening history in a narrow dark-mode window"></a>
</p>

Screenshots show the V0.2.7-GA interface with demo tracks, artwork, and lyrics.

## Getting started

Extract the complete Windows x64 portable ZIP to a writable folder and open **`Relaxer.exe`** in the root folder. The package includes its runtime dependencies.

- Use `Relaxer.exe --experimental-vst3` to enable the VST3 preview, or `Relaxer.exe --widgets` for the compatibility interface.
- Your library lives in the adjacent `data/` folder by default. To choose a different location, use `Relaxer.exe --data "absolute path to your data folder"`.
- Before upgrading, close the older version, back up `data/`, and extract the new package into a separate folder.

## Building and licenses

Relaxer uses C++17, Qt 6, QML, and FFmpeg. Windows builds use MSYS2 UCRT64, CMake, and Ninja. See the [build and source guide](docs/releases/v0.2.7-GA/BUILD-AND-SOURCE.md) for matching dependencies and source archives.

For development entry points, see the [repository layout](docs/REPOSITORY-LAYOUT.md).

Relaxer-authored code is licensed under [GPL-3.0-only](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) and [references](REFERENCES.md) for dependency licenses, credits, and corresponding source.
