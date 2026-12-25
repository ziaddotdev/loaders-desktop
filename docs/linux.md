# The Linux build

The same Compose app, packaged for Linux with `jpackage`, with the download tools
inside the package.

## What comes out

| File | What it is |
| --- | --- |
| `desktop/build/compose/binaries/main/app/LOADERS/` | the app image: `bin/LOADERS` plus its own runtime |
| `desktop/build/linux-packages/loaders_<version>_amd64.deb` | the Debian package, installs to `/opt/loaders` |
| `desktop/build/linux-packages/loaders-<version>-1.x86_64.rpm` | the RPM, same layout |

None of them needs Java on the machine. The runtime is inside.

## Build it

Linux only, JDK 21, and the machine's own packaging tools:

```
sudo apt-get install -y fakeroot rpm     # rpm only for the .rpm
./gradlew :desktop:createDistributable   # app image
./gradlew :desktop:packageDeb            # .deb
./gradlew :desktop:packageRpm            # .rpm
```

`.github/workflows/linux.yml` does the same three steps on `ubuntu-22.04` and
attaches the results to the run. jpackage builds only for the system it runs on,
so this cannot be cross-built from Windows or macOS.

## What is inside the package

`lib/tools/` carries the Linux builds of the three programs the app shells out to:

| File | Source |
| --- | --- |
| `yt-dlp` | the `yt-dlp_linux` (or `yt-dlp_linux_aarch64`) asset of the latest yt-dlp release |
| `ffmpeg` | the static `ffmpeg-master-latest-linux64-lgpl` build from BtbN/FFmpeg-Builds |
| `ffprobe` | the same archive |

`lib/tools/VERSIONS.txt` records which build went in. `Toolchain` looks in
`binDir` first (so an in-app engine update still wins), then `lib/tools`, then
`PATH`.

That is why the package is large: the two FFmpeg binaries are about 148 MB each
before compression. Without them the app would need `ffmpeg` installed on the
machine, which is what the Windows build avoids by downloading it on first run.

Deno, the JavaScript runtime yt-dlp uses for YouTube signatures, is not in the
package: the app fetches it on first launch into `~/.local/share/loaders/bin`,
exactly as it does on Windows.

## Where the app keeps its files

`~/.local/share/loaders/` (`$XDG_DATA_HOME/loaders` if that is set): the settings
file, the download list, the log, and the fetched engines. Nothing else, and
nothing leaves the machine.

## The `.deb`

Installs to `/opt/loaders`, adds a menu entry in `AudioVideo`, and depends on the
X11/GL/font libraries the runtime links against. `dpkg-deb -I` on the built
package lists them.

jpackage asks `dpkg-deb` for its default compression, which is `xz`. On a package
this size that is a single-threaded minute or two per build. It is a normal
`.deb` either way.
