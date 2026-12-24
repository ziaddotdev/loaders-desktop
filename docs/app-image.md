# The app-image contract

The updater replaces the installed folder with an unpacked release zip. Both
sides must agree on what a complete image is. This list is the single source:
`Updater.checkStaged` and the swap script both check exactly these entries, and
nothing else.

| Path | What it is |
| --- | --- |
| `LOADERS.exe` | the launcher jpackage generates |
| `app/loaders.jar` | the application itself |
| `runtime/bin/server/jvm.dll` | the bundled JVM |
| `runtime/release` | the runtime's own version file |
| `VERSION` | written by the updater, carries the version being installed |

A jpackage image has **no `java.exe` and no `javaw.exe`**: the launcher loads
`jvm.dll` directly. Never check for a launcher binary, and never ship a fake one
to satisfy a check.

Verified against the published v0.7.2 zip: `runtime/bin/server/jvm.dll`
14,003,320 bytes, `runtime/release` 186 bytes, `javaw.exe` absent.

An installed build older than this contract cannot update itself: the broken
check lives inside the running copy, so that one install is manual. Every
install made from a build at or after this contract updates normally.
