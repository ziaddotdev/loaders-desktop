# LOADERS — Desktop

The desktop side of LOADERS: a small Kotlin + Compose Desktop app that downloads
videos with **yt-dlp** and **ffmpeg**. Dark UI, gold accent, Arabic and English.

Same look and the same core features as the Android app, built to run on Windows
with no Java installed.

## What it does

- Paste a video link, pick a quality, download.
- Paste a playlist link: the app lists the videos and you pick which ones to grab.
- Subtitles come along when the site has them (Arabic and English preferred). A
  missing or failing subtitle never breaks the video download.
- Progress bar with speed and remaining time, two downloads at a time.
- A list of active and finished downloads, with open-file and open-folder.
- A download folder you choose once; the app remembers it.
- Arabic / English toggle (Arabic is the default).
- No tracking, no analytics, no telemetry.

First launch fetches yt-dlp and ffmpeg from GitHub (about 120 MB) and says so on
screen. They are kept in `%LOCALAPPDATA%\LOADERS\bin` on Windows and
`~/.local/share/loaders/bin` elsewhere.

## Run it on Windows

Download `LOADERS-windows-x64.zip` from the latest
[release](../../releases) (or from the artifacts of the latest Actions run),
unzip it anywhere and double click `LOADERS.exe`. The Java runtime is inside the
folder.

## Build it yourself

Needs JDK 21. The Windows package is built on Windows, in CI:

```
gradlew.bat createDistributable
```

The result is `build\compose\binaries\main\app\LOADERS\` — a self-contained
folder with a bundled runtime and `LOADERS.exe`.

On Linux/macOS the same task produces the local variant:

```
./gradlew createDistributable
```

### GitHub Actions

`.github/workflows/windows.yml` builds the Windows zip on `windows-latest` and
uploads it as the `LOADERS-windows-x64` artifact on every push to `main`. Push a
tag (`git tag v0.1.0 && git push origin v0.1.0`) and the same zip is attached to
that GitHub release.

## Layout

Three modules, one build:

```
core/     the download engine, shared by the app and the CLI
  Engine.kt        runs yt-dlp as a process, parses progress, probes links, subtitles
  Toolchain.kt     finds, or fetches, yt-dlp / ffmpeg / deno
  Formats.kt       turns a probe into the exact stream id to download
  Media.kt         the "plays everywhere" H.264/AAC pass
  Config.kt        paths and saved settings (plain properties file, local only)
  Model.kt         download task and quality levels
  Strings.kt       Arabic and English copy
  Log.kt           the local log, scrubbed
  library/         the download history
  updates/         the in-app updater and the changelog

cli/      the terminal program: `loaders <link>`, no window, no Compose UI

desktop/  the Compose Desktop app
  Main.kt          window and entry point
  UI.kt            Compose UI (theme, header, input card, download rows, folder bar)
  State.kt         app state, folder picker, open file/folder
  WindowPrefs.kt   window geometry
  ui/              the rest of the screens
```

## Notes

- Downloads are plain files in the folder you pick. Nothing is uploaded.
- Cancel stops the yt-dlp process; the `.part` file is left behind for a retry.
- LOADERS is free software under the GNU General Public License v3.0; see
  `LICENSE`. There is no tracking, no analytics and no telemetry.
