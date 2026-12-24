# What the Windows app image must contain

The in-app updater downloads the release zip, unpacks it, checks the result, and then
swaps it in for the running app folder. That check is the contract between packaging
and the updater. If packaging stops producing any of these, updates break for everyone
who is already installed, and no new release can repair them, because the check that
runs is the one compiled into the app they already have.

The zip must contain, at its root:

| Path | What it is |
| --- | --- |
| `LOADERS.exe` | the launcher |
| `VERSION` | the version marker, plain text, matching the release tag without the `v` |
| `app/loaders.jar` | the app's own jar, under this exact name |
| `runtime/bin/javaw.exe` | the bundled Java runtime |
| `app/` and `runtime/` | the rest of the image, dependency jars included |

`checkStaged` in `src/main/kotlin/app/loaders/updates/Updates.kt` enforces the first four,
and the swap script it writes re-checks `LOADERS.exe` and `app/loaders.jar` before it
touches the installed folder. `VERSION` is compared with the release version when it is
present.

## Why the jar name is fixed by the build

jpackage names the app's own jar after the Gradle project and a content hash, for example
`app/loaders-desktop-0.7.2-1b6d9efd42b46ad4ecb47be6d1227.jar`. That name changes with
every version and every build, so it cannot be the name the updater looks for. The build
therefore renames it: `createDistributable` runs `renameMainJar` in `build.gradle.kts`,
which moves the jar to `loaders.jar` and rewrites the classpath line in `app/LOADERS.cfg`
(or `lib/app/LOADERS.cfg` on Linux). Both the zip and the MSI are produced from that same
image, so both carry the fixed name.

The updater accepts `app/loaders.jar` first, and falls back to a single `loaders*.jar`
only when there is exactly one. Zero or several matches fail with a clear message rather
than guessing. That tolerance is a safety net for images built before 0.7.2; the fixed
name is the contract.

## Checking a build before it is published

After a Windows build, list the zip and confirm the rows above:

```
unzip -l LOADERS-windows-x64.zip | grep -E 'LOADERS.exe|VERSION|app/loaders.jar|runtime/bin/javaw.exe'
```

`app/loaders.jar` must appear, and `app/` must not contain a second `loaders-desktop-*.jar`.
