# LOADERS in Docker

The entrypoint is the CLI, so a container downloads one link per run:

```
docker run --rm --init -u "$(id -u):$(id -g)" \
  -v /volume1/downloads:/downloads \
  -v /volume1/docker/loaders:/config \
  loaders "https://www.youtube.com/watch?v=..."
```

## Is it verified?

Yes, by `.github/workflows/docker.yml`, on a runner that has a daemon. That job
builds the image and then uses it: it checks the container runs as uid 1000 and
not root, that `--help` and `--version` print, that yt-dlp, ffmpeg and deno are
inside, and then downloads a clip that the runner itself serves over HTTP, so a
red step means the image rather than some outside host.

What that run measured on 2026-12-25 (run 51815892499):

| | |
| --- | --- |
| image size | 728 MB |
| user | `uid=1000(loaders) gid=1000(loaders)` |
| ffmpeg | 5.1.9-0+deb12u1, from Debian |
| yt-dlp | `/usr/local/bin/yt-dlp`, the release baked at build time |
| download inside the container | `done: /downloads/out/clip.mp4 (44.6 KB)`, exit code 0 |

## Build it

From the root of the repository:

```
docker build -f docker/Dockerfile -t loaders .
```

Both architectures build from the same file:

```
docker buildx build -f docker/Dockerfile --platform linux/amd64,linux/arm64 -t loaders .
```

The build stage needs network access: Gradle fetches the Kotlin and Compose
artifacts, and the image bakes the yt-dlp and deno releases that match
`TARGETARCH`.

## What is in the image

| Piece | Where it comes from |
| --- | --- |
| the CLI | `:cli:cliJar` from this repository |
| the Java runtime | `jlink`, with `java.base java.net.http java.logging jdk.crypto.ec` only, no `java.desktop` |
| yt-dlp | the `yt-dlp_linux` (or `_aarch64`) asset of the latest yt-dlp release |
| deno | the JavaScript runtime yt-dlp needs for YouTube signatures |
| ffmpeg, ffprobe | Debian `bookworm-slim`'s `ffmpeg` package |

Because all three are on `PATH`, a container never downloads a tool at run time.
`ffmpeg` pulls in its own library dependencies, which is most of the image size.

## Volumes

| Path | What it holds |
| --- | --- |
| `/downloads` | the finished files. This is the only place a download is written. |
| `/config` | settings, the download list and the log (`LOADERS_DATA_DIR`). |

Both are declared `VOLUME`, so a run without `-v` still works, into an anonymous
volume you can find with `docker volume ls`.

## Environment variables

| Variable | Default in the image | What it does |
| --- | --- | --- |
| `LOADERS_DATA_DIR` | `/config` | where settings, the log and the download list live |
| `LOADERS_DOWNLOAD_DIR` | `/downloads` | the folder used when `--out` is not given |
| `HOME` | `/config` | so anything that reaches for a home folder stays on the volume |

Every CLI flag works: pass it after the image name.

```
docker run --rm -v "$PWD/dl:/downloads" -v "$PWD/cfg:/config" loaders \
  "https://..." -Q 720 --no-subtitles
docker run --rm -v "$PWD/dl:/downloads" -v "$PWD/cfg:/config" loaders \
  "https://www.youtube.com/playlist?list=..." --list
```

## Not root

The image runs as uid 1000, gid 1000. A bind mount has to be writable by that
user:

```
sudo chown -R 1000:1000 /volume1/downloads /volume1/docker/loaders
```

or run with the owner of the folders instead:

```
docker run --rm -u "$(id -u):$(id -g)" ...
```

## Synology and QNAP

Both run containers as root by default, which is exactly what the image avoids,
so pass the user explicitly:

- **Synology (Container Manager / DSM 7):** create the project from the Dockerfile
  or import the image, then add two folder mounts, `/downloads` and `/config`,
  pointing at shared folders. Set the user to the uid/gid that owns those folders
  (`id <user>` over SSH gives it). Give it network access to the internet; nothing
  needs a published port, because nothing listens.
- **QNAP (Container Station):** same two mounts, same user setting.

Practical notes for a NAS:

- Needs a 64-bit x86 or arm64 CPU (the image builds for both) and about 1 GB of
  RAM for the JVM plus ffmpeg during a merge.
- A download that is interrupted leaves a `.part` file next to the target; running
  the same link again starts a new file rather than resuming.
- `--init` (or `docker run --init`) is worth keeping: yt-dlp and ffmpeg are child
  processes, and an init reaps them if one is killed.
- Stopping the container with `docker stop` sends SIGTERM, which the CLI's
  shutdown hook turns into "stop the download", exit code 130.

## Exit codes

The container exits with the CLI's own code: `0` downloaded, `1` failed, `2` bad
arguments, `3` a tool is missing, `4` the folder is not writable or is nearly
full, `5` nothing downloaded (a playlist without `--playlist`), `130` stopped.
A NAS scheduler can key on that.
