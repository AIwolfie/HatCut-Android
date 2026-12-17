<div align="center">

<img src="docs/images/hatcut.svg" alt="HatCut blue camera and play icon" width="132" />

# HatCut

### Cut. Style. Export. Done.

**A private, open-source Android video editor with a Rust engine — no accounts, no cloud, no watermark.**

[![Made by AIwolfie](https://img.shields.io/badge/Made%20by-Mayank%20Malaviya%20(AIwolfie)-7C3AED?style=for-the-badge&logo=starship&logoColor=white)](https://aiwolfie.online)
[![GitHub](https://img.shields.io/badge/GitHub-AIwolfie-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/AIwolfie)
[![YouTube](https://img.shields.io/badge/YouTube-AIwolfie-FF0000?style=for-the-badge&logo=youtube&logoColor=white)](https://youtube.com/@AIwolfie)
[![Website](https://img.shields.io/badge/Website-aiwolfie.online-06B6D4?style=for-the-badge&logo=googlechrome&logoColor=white)](https://aiwolfie.online)

<br>

![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Engine](https://img.shields.io/badge/Engine-Rust-000000?style=flat-square&logo=rust&logoColor=white)
![UI](https://img.shields.io/badge/UI-Kotlin%20%2B%20Jetpack%20Compose-4285F4?style=flat-square&logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/License-AGPL--3.0--or--later-7C3AED?style=flat-square&logo=opensourceinitiative&logoColor=white)
![Status](https://img.shields.io/badge/Status-Beta-F59E0B?style=flat-square)
![Local & Private](https://img.shields.io/badge/Privacy-100%25%20on--device-10B981?style=flat-square&logo=shield&logoColor=white)

<br>

[**Features**](#-features) · [**Screenshots**](#-screenshots) · [**Download**](#-download) · [**Build it**](#-build-it) · [**Credits**](#-credits)

</div>

<br>

<div align="center">
  <img src="docs/images/editor.png" alt="HatCut editor — preview, timeline, and editing tools" width="270" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/effects.png" alt="HatCut video effects panel" width="270" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/captions.png" alt="HatCut automatic captions panel" width="270" />
</div>

<br>

---

## ✨ Why HatCut?

| | |
|---|---|
| 🎬 **Full timeline editor** | Trim, split, move, duplicate, replace, multi-select, undo/redo, keyframes and pinch-to-zoom — all on your phone. |
| ⚡ **Rust-powered engine** | A native Rust renderer with GPU compositing keeps previews smooth and exports fast. |
| 🎨 **80+ filters & effects** | Cinematic filters, video effects, transitions, body effects, masks, chroma key and more. |
| 🔤 **Text that pops** | Templates, fonts, styles, word art, bubbles, animations and text-to-speech. |
| 🎙️ **Captions & audio** | On-device auto captions, voiceover, sound effects, voice isolation and noise reduction. |
| 🧠 **AI on-device** | Background removal, photo enhancement and speech tools run locally — no cloud required. |
| 🔒 **Yours alone** | No account, no ads, no telemetry, no uploads. Your projects never leave your phone. |
| 🆓 **Free & open source** | AGPL-3.0-or-later. Read it, fork it, improve it. |

---

## 🚀 Features

<table>
<tr>
<td width="50%" valign="top">

### 🎞️ Editing
- Built from your phone's videos and photos, or shared into HatCut
- Autosave, rename, duplicate, delete and trash/restore
- Timeline: trim, move, split, delete, duplicate, replace
- Multi-select, undo & redo, pinch-to-zoom
- Speed curves, freeze frame, reverse, volume & fades
- Crop, straighten, chroma key and keyframes
- Preset masks and custom outlines with up to 64 points, feathering and inversion
- Overlays, layers, blend modes, opacity & animations
- AutoCut, auto reframe, collage and cover maker

</td>
<td width="50%" valign="top">

### 🎨 Looks & effects
- 80+ filters previewed on your own clip
- Video effects: Motion, Light, Distort, Retro, Stylize, Split, Blur
- Transitions: Dissolve, Glitch, RGB Split, Iris, Shape Wipe, Light Leak and more
- Body effects, relight, retouch, enhance
- Adjustments: HSL, curves, colour wheels, brilliance & clarity
- Remove background (on-device model, downloaded once)
- Stickers, labels, shapes and drawing tools

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🔤 Text & captions
- Text templates, fonts, styles, word art and bubbles
- Text animations, curves, glow, outline and shadow
- Text to speech
- Captions from speech, made on the phone
- Typed captions, caption templates and SRT import/export
- Auto lyrics and auto reframe

</td>
<td width="50%" valign="top">

### 🎧 Audio
- Sound effects library, generated on the phone
- Voiceover recording and audio extraction
- Voice effects, noise reduction and isolate voice
- Audio fades, volume and speed control
- Beats detection and beat-synced editing

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 📤 Export & share
- Export from 480p up to 4K
- 24–60 fps, adjustable bitrate
- Export as video, GIF or still photo
- Estimated file size before export
- Saves to gallery and shares to any app
- Background export with progress notification

</td>
<td width="50%" valign="top">

### 🔐 Privacy first
- No account or sign-in
- No ads, no tracking, no analytics
- No cloud storage or uploads
- Models download only when you ask for a feature
- Works offline after setup

</td>
</tr>
</table>

---

## 📸 Screenshots

### Custom masking

Select a clip, tap **Edit**, then scroll the bottom toolbar to **Mask → Custom**.

- **Warp** pins the image to corners A–D. Drag a corner to change perspective or stretch an overlay beyond its original edges. New custom masks start with Warp on. For a saved mask, tap **Warp** to enable it.
- Tap any yellow edge to add a point. Drag it to bend the outline or hold it to remove it. You can add up to 60 points alongside the four permanent corners.
- Points stop at the main video frame. If a saved point is outside the frame, grab its handle at the nearest edge and drag it back in.
- Turn **Warp** off to cut a shape out of a stationary image, as shown below. **Invert** switches to this mode and keeps the area outside the outline.
- Drag inside the outline to move it, use two fingers to resize and rotate it, or tap **Adjust → Feather** to soften the edges.

<div align="center">
<table>
<tr>
<td align="center"><img src="docs/images/warp-off.png" alt="A landscape grid clipped within its original height" width="230" /><br><sub><b>Warp off</b></sub></td>
<td align="center"><img src="docs/images/warp-on.png" alt="The same grid stretched to all four pins in a portrait project" width="230" /><br><sub><b>Warp on</b></sub></td>
<td align="center"><img src="docs/images/warp-drag.png" alt="Perspective changes as corner B moves up and left" width="230" /><br><sub><b>Move corner B</b></sub></td>
</tr>
<tr>
<td colspan="3" align="center"><img src="docs/images/mask-points.png" alt="Six-point mask with two extra pins reshaping a warped grid" width="230" /><br><sub><b>Add points along the edges</b></sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/mask-picker.png" alt="Custom beside None in the Mask panel" width="230" /><br><sub><b>Choose Custom</b></sub></td>
<td align="center"><img src="docs/images/mask-custom.png" alt="Four draggable corners outlining a custom mask on a color-bar clip" width="230" /><br><sub><b>Drag the corners</b></sub></td>
<td align="center"><img src="docs/images/mask-inverted.png" alt="Inverted mask showing only the color bars outside the outline" width="230" /><br><sub><b>Invert the mask</b></sub></td>
</tr>
</table>
</div>

### Editor and tools

<div align="center">

<table>
<tr>
<td align="center"><img src="docs/images/clip-tools.png" alt="Clip tools" width="230" /><br><sub><b>Clip tools</b><br>Split, volume, speed, crop & more</sub></td>
<td align="center"><img src="docs/images/filters.png" alt="Filters" width="230" /><br><sub><b>Filters</b><br>80+ looks previewed on your clip</sub></td>
<td align="center"><img src="docs/images/transitions.png" alt="Transitions" width="230" /><br><sub><b>Transitions</b><br>Every tile animated with your clips</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/text.png" alt="Text" width="230" /><br><sub><b>Text & titles</b><br>Templates, fonts, styles & effects</sub></td>
<td align="center"><img src="docs/images/stickers.png" alt="Stickers" width="230" /><br><sub><b>Stickers & labels</b><br>Drawn right in the app</sub></td>
<td align="center"><img src="docs/images/sounds.png" alt="Sound effects" width="230" /><br><sub><b>Sound FX</b><br>Swooshes, pops, bells & booms</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/effects.png" alt="Effects" width="230" /><br><sub><b>Video effects</b><br>On a clip or its own row</sub></td>
<td align="center"><img src="docs/images/captions.png" alt="Captions" width="230" /><br><sub><b>Auto captions</b><br>Made on the phone from speech</sub></td>
<td align="center"><img src="docs/images/export.png" alt="Export" width="230" /><br><sub><b>Export</b><br>480p to 4K, GIF or photo</sub></td>
</tr>
<tr>
<td align="center" colspan="1"><img src="docs/images/home.png" alt="Home" width="230" /><br><sub><b>Home</b><br>Start a video or photo, then your projects</sub></td>
<td align="center" colspan="2"><img src="docs/images/editor.png" alt="Editor" width="230" /><br><sub><b>The editor</b><br>Preview, transport controls and a full timeline</sub></td>
</tr>
</table>

</div>

---

## Project safety and playback

- Open a project's menu in **Projects** and choose **Back up project**. Store the ZIP privately. It contains the edit, project media and recordings without encryption. Use **Settings → Restore project backup** to import a trusted ZIP as a new project.
- HatCut checks for missing project media when opening a project. You can also use **Relink missing media** in its menu. Select the original file for each missing source to preserve timing and edits.
- Playback adapts its preview resolution to memory and skipped frames. A paused preview returns to higher detail. Export resolution is independent. Video export checks the device's H.264 encoding capabilities before rendering.
- Choose **System**, **Light** or **Dark** in Settings. The editing canvas and timeline retain a dark background.
- A recent crash summary can be reviewed, deleted or included in an email via **Settings → Report a bug or send feedback**. No crash reports are automatically sent by HatCut.
- Google Play may request a review after three successful exports. The app waits at least 90 days between requests.

## Help and updates

The first launch includes a short editing tutorial. Replay it under **Settings → Getting started**. **Report a bug or send feedback** opens a draft in your email app for review.

Google Play builds check for updates on Home. A dismissed version can be offered again after 24 hours. **Settings → Check for updates** checks immediately. When a flexible update finishes downloading, return Home and choose when to restart. Sideloaded debug APKs cannot receive Play updates.

To [test updates through Google Play](https://developer.android.com/guide/playcore/in-app-updates/test), install the first build with update support from an internal testing track. Publish a second build to that track with a higher version code, the same application ID and the same signing identity. Use the eligible tester account to open the older build once the new release is available.

## 📥 Download

HatCut is in **beta**. Grab the latest APK from the GitHub Releases page:

<div align="center">

[![Download APK](https://img.shields.io/badge/Download-Latest%20APK-7C3AED?style=for-the-badge&logo=github&logoColor=white)](https://github.com/AIwolfie/HatCut-Android/releases)

</div>

> **Requirements:** Android 10 (API 29) or newer · 64-bit ARM phone (`arm64-v8a`)

---

## 🛠️ Build it

*One Gradle command builds the app: it compiles the Rust engine with [cargo-ndk](https://github.com/bbqsrc/cargo-ndk) and generates the Kotlin bindings. FFmpeg and sherpa-onnx are fetched and built first, once.*

```bash
# 1. Enter the Rust workspace
cd src

# 2. Build the native dependencies (with ANDROID_HOME pointing at your Android SDK)
scripts/ffmpeg-mobile.sh aarch64-linux-android
scripts/sherpa-mobile.sh aarch64-linux-android
eval "$(scripts/mobile-env.sh aarch64-linux-android)"

# 3. Build the app
cd crates/hatcut-android/android
./gradlew assembleRelease
```

<details>
<summary><b>Required tools</b> (click to expand)</summary>

```
Linux or macOS (on Windows, use WSL)
rustup (installs the toolchain named in rust-toolchain.toml)
rustup target add aarch64-linux-android
cargo install cargo-ndk --version 4.1.2 --locked
Android SDK (API 37) and NDK 29.0.14206865
JDK 17 or newer
cmake, make, clang (libclang-dev), curl
~10 GB free disk space
```

</details>

---

## 🧱 Tech stack

<div align="center">

| Layer | Technology |
|:---:|:---|
| **UI** | Kotlin · Jetpack Compose · Material 3 · AndroidX |
| **Engine** | Rust — custom media pipeline with GPU compositing |
| **Bridge** | UniFFI (Rust → Kotlin bindings) · JNA |
| **Media** | FFmpeg (LGPL-2.1-or-later, built from source) |
| **AI / Speech** | ONNX Runtime · sherpa-onnx · whisper.cpp |
| **Icons** | Lucide (ISC) · Material Symbols (Apache-2.0) |

</div>

---

## 🤝 Credits

<div align="center">

### Built with ❤️ by **Mayank Malaviya** — better known as **AIwolfie**

[![Website](https://img.shields.io/badge/aiwolfie.online-06B6D4?style=for-the-badge&logo=googlechrome&logoColor=white)](https://aiwolfie.online)
[![GitHub](https://img.shields.io/badge/AIwolfie-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/AIwolfie)
[![YouTube](https://img.shields.io/badge/AIwolfie-FF0000?style=for-the-badge&logo=youtube&logoColor=white)](https://youtube.com/@AIwolfie)
[![Email](https://img.shields.io/badge/mayankmalaviya3@gmail.com-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:mayankmalaviya3@gmail.com)

</div>

HatCut is a rebranded fork of **CapCraft for Android** by the ArtCraft Team and CapCraft contributors, built on the **Concat** engine by [jub0t](https://github.com/jub0t) and the Concat contributors. Their original work made this project possible — thank you.

Third-party notices and licences are bundled in the app under **Settings → Licences** and in [`NOTICE`](NOTICE), [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md), and [`src/crates/hatcut-android/NOTICE.md`](src/crates/hatcut-android/NOTICE.md).

---

## 📄 License

Licensed under the **[GNU Affero General Public License v3.0 or later](LICENSE)**.

HatCut is not affiliated with, endorsed by, or connected to ByteDance or CapCut.

<br>

<div align="center">
  <sub>Made with ❤️ by <a href="https://aiwolfie.online">Mayank Malaviya (AIwolfie)</a></sub>
</div>
