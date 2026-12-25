# syntax=docker/dockerfile:1
#
# LOADERS CLI in a container: the entrypoint is the terminal downloader, with a
# mounted download volume and a mounted config volume, and it does not run as
# root.
#
#   docker build -f docker/Dockerfile -t loaders .
#   docker run --rm --init -u "$(id -u):$(id -g)" \
#     -v /volume1/downloads:/downloads -v /volume1/docker/loaders:/config \
#     loaders "https://www.youtube.com/watch?v=..."
#
# See docs/docker.md for the NAS notes and every environment variable.
#
# This program is free software under the GNU General Public License v3.0.
# The full text is in LICENSE at the root of this repository.

# ---- build: one jar and a runtime that holds nothing the CLI does not need ----
FROM eclipse-temurin:21-jdk-jammy AS build
ARG TARGETARCH=amd64
WORKDIR /src
COPY gradle gradle
COPY gradlew gradlew
COPY gradle.properties settings.gradle.kts build.gradle.kts ./
COPY core core
COPY cli cli
COPY desktop/build.gradle.kts desktop/build.gradle.kts
COPY packaging packaging
COPY LICENSE LICENSE
RUN chmod +x gradlew \
 && ./gradlew --no-daemon --stacktrace :cli:cliJar \
 && jlink --add-modules java.base,java.net.http,java.logging,jdk.crypto.ec \
          --strip-debug --no-man-pages --no-header-files --compress=zip-6 \
          --output /opt/runtime \
 && /opt/runtime/bin/java -version

# The tools the CLI shells out to. They go in the image so a container never has
# to fetch anything at run time, and they are the architecture-matched builds.
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates unzip \
 && case "$TARGETARCH" in \
      arm64) YTDLP=yt-dlp_linux_aarch64; DENO=deno-aarch64-unknown-linux-gnu.zip ;; \
      *)     YTDLP=yt-dlp_linux;         DENO=deno-x86_64-unknown-linux-gnu.zip ;; \
    esac \
 && curl -fsSL -o /opt/yt-dlp "https://github.com/yt-dlp/yt-dlp/releases/latest/download/$YTDLP" \
 && chmod +x /opt/yt-dlp \
 && curl -fsSL -o /tmp/deno.zip "https://github.com/denoland/deno/releases/latest/download/$DENO" \
 && unzip -q -o /tmp/deno.zip -d /opt/deno-bin \
 && mv /opt/deno-bin/deno /opt/deno \
 && chmod +x /opt/deno \
 && rm -rf /tmp/deno.zip /opt/deno-bin \
 && /opt/yt-dlp --version && /opt/deno --version

# ---- runtime ----
FROM debian:bookworm-slim

# ffmpeg and ffprobe come from the distribution: the CLI uses them to merge the
# video and audio streams and to check the result plays everywhere.
RUN apt-get update && apt-get install -y --no-install-recommends \
      ffmpeg ca-certificates \
 && rm -rf /var/lib/apt/lists/*

COPY --from=build /opt/runtime /opt/loaders/runtime
COPY --from=build /opt/yt-dlp /usr/local/bin/yt-dlp
COPY --from=build /opt/deno /usr/local/bin/deno
COPY --from=build /src/cli/build/libs/loaders-cli.jar /opt/loaders/loaders-cli.jar
COPY LICENSE /opt/loaders/LICENSE

# Not root: a fixed uid/gid so a bind mount can be chowned once and stay right.
RUN groupadd -g 1000 loaders \
 && useradd -u 1000 -g 1000 -M -s /usr/sbin/nologin loaders \
 && mkdir -p /downloads /config \
 && chown -R 1000:1000 /downloads /config

# The two volumes. /config holds settings, the log and the download list;
# /downloads is where the files land. Nothing else is written.
VOLUME ["/downloads", "/config"]
ENV LOADERS_DATA_DIR=/config \
    LOADERS_DOWNLOAD_DIR=/downloads \
    HOME=/config

USER 1000:1000
WORKDIR /downloads

ENTRYPOINT ["/opt/loaders/runtime/bin/java", "-Dfile.encoding=UTF-8", "-XX:+UseSerialGC", "-XX:MaxRAMPercentage=75", "-jar", "/opt/loaders/loaders-cli.jar"]
CMD ["--help"]
