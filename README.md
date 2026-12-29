<div align="center">
  <img src="app/src/main/ic_launcher-web.png" width="112" alt="Retro Music Expressive icon">
  <h1>Retro Music Expressive</h1>
  <p>A music player for your own library, with expressive design and room to make the sound your own.</p>
  <p>
    <a href="https://github.com/sofutoandowettox/RetroMusicPlayer/releases/download/v7.1.4-expressive/RetroMusic-Expressive-7.1.4-debug.apk"><strong>Download APK 7.1.4</strong></a>
    &nbsp; · &nbsp;
    <a href="https://github.com/sofutoandowettox/RetroMusicPlayer/releases/tag/v7.1.4-expressive">Release notes</a>
    &nbsp; · &nbsp;
    <a href="https://github.com/RetroMusicPlayer/RetroMusicPlayer">Original project</a>
  </p>
  <p><img src="https://img.shields.io/badge/Android-8E9FC5?logo=android&logoColor=white" alt="Android"> <img src="https://img.shields.io/badge/Material_3-Expressive-8E82C3" alt="Material 3 Expressive"> <img src="https://img.shields.io/badge/license-GPL--3.0-596B9E" alt="GPL-3.0"></p>
</div>

---

## Your music, your space

Retro Music Expressive is a community fork of [Retro Music Player](https://github.com/RetroMusicPlayer/RetroMusicPlayer). It brings a refreshed interface to your local music collection while keeping familiar library navigation and player choices.

<div align="center">
  <img src="app/src/main/res/drawable-nodpi/player_preview_md3.png" width="210" alt="Material 3 Expressive player">
  <img src="app/src/main/res/drawable-nodpi/player_preview_adaptive.png" width="210" alt="Adaptive player">
  <img src="app/src/main/res/drawable-nodpi/player_preview_blurcard.png" width="210" alt="Blur card player">
  <p><em>Three of the available player styles. Screens show a test library.</em></p>
</div>

## Retro Wrapped

Open **⋮ → Retro Wrapped** in your library. Switch between day, week, month and year to see listening time, your top five tracks, artists and albums, and how often you skip. Tap a date in the activity calendar to explore that day's history.

<div align="center">
  <img src="docs/wrapped-month.png" width="240" alt="Monthly listening time, activity calendar and top tracks">
  <img src="docs/wrapped-year.png" width="240" alt="Year in music and favorite picks with share buttons">
  <p><em>Retro Wrapped with a test library</em></p>
</div>

Listening stats start with 7.1.4 and stay on your device. Paused time is excluded. In the **Year** view, choose **Share card** to export a PNG of your totals or favorites.

## Make it yours

- **Expressive design** — refreshed library, settings, dialogs, and 18 player styles, with portrait and landscape layouts.
- **Playback effects** — Slowed, Speed Up, and stereo reverb presets, plus controls for speed, pitch, and room size.
- **Your collection** — browse local tracks, albums, artists, and playlists with updated artwork and controls.
- **Folder albums** — browse music grouped by its device folder, with automatic updates after Android indexes new files. Switch back to tag-based albums in the menu.
- **Make it personal** — choose folder artwork, rearrange albums and drag tracks into your preferred order. Hold a track near either edge to scroll automatically. New tracks appear at the top in manual order.
- **Discover more** — browse suggestions and recent plays on the refreshed home screen, with cover-inspired colors and animated transitions.

## Install

1. Download the [7.1.4 APK](https://github.com/sofutoandowettox/RetroMusicPlayer/releases/download/v7.1.4-expressive/RetroMusic-Expressive-7.1.4-debug.apk) on your Android device.
2. Open it and allow installation from your browser or file manager if Android asks.
3. Grant access to your audio files when prompted.

This is a preliminary F-Droid debug build. It installs alongside the original Retro Music app, with separate settings and playlists. If you already use Expressive 7.1.3, install this APK over it to keep your data.

## Build from source

Open the project in Android Studio or build the F-Droid debug variant with `./gradlew :app:assembleFdroidDebug`. The APK is created under `app/build/outputs/apk/fdroid/debug/`.

## Credits and license

Built on [Retro Music Player](https://github.com/RetroMusicPlayer/RetroMusicPlayer) by its contributors. Playback effects draw inspiration from Tishe. This is an independent community fork and is not an official Retro Music release.

Licensed under [GPL-3.0](LICENSE.md). See the [original repository](https://github.com/RetroMusicPlayer/RetroMusicPlayer) for upstream documentation and credits.
