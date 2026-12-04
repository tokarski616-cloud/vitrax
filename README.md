# Vitrax

A single-player Minecraft **1.21.11** Fabric utility client: an animated
ImGui-style menu drawn natively on Minecraft's UI layer, plasma world visuals,
a custom sky, and a media card that reads whatever is playing on your desktop.

> **Pinned to 1.21.11.** Vitrax is written against the 1.21.11 render-state and
> gizmo APIs. It will not load on other Minecraft versions by design.

![The Vitrax menu next to the in-game HUD](artifacts/preview.png)

Left: the menu — category rail, module list and settings inspector.
Right: in game — the plasma ESP column, crosshair plasma and media card.

> The image above is a rendered mockup of the interface, not a game screenshot.

---

## Requirements

| Thing | Version |
| --- | --- |
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.141.6+1.21.11 |
| Java | 21+ |
| CMake | 3.16+ (building only) |

## Install

1. Install Fabric Loader for 1.21.11.
2. Drop `fabric-api` and `vitrax-1.0.0.jar` into `.minecraft/mods`.
3. Launch, join a single-player world.

The jar contains the native media bridge for the platform it was **built on**
(see *Cross-platform* below). A Linux jar ships `native/linux/libvitrax_media.so`,
a Windows jar ships `native/windows/vitrax_media.dll`, and so on.

## Controls

| Key | Action |
| --- | --- |
| `Right Shift` | Open / close the Vitrax menu |
| `Esc` | Close the menu |
| Click a module row | Select it; the inspector on the right shows its settings |
| Click a module's switch | Toggle the module |
| Click a keybind chip, then a key | Rebind that module |

Settings, theme, keybinds and module state save to `config/vitrax/settings.properties`
immediately on change.

---

## Modules

**Combat** — KillAura, AimAssist, TriggerBot, AutoClicker
**Movement** — Fly, Sprint, NoSlow
**Visuals** — ESP (rising plasma columns), CustomSky, CrosshairPlasma,
Nametags, Trajectories, HitMarker, Fullbright
**Media** — MediaHud (the Spotify / now-playing card)
**Client** — Hud, SelfDestruct

### The signature visuals

- **Plasma ESP** — a white plasma column circles each player and climbs from
  their feet to their head, drawn with 1.21.11 gizmos so it sits correctly in
  the world and respects occlusion.
- **Crosshair plasma** — the vanilla crosshair is replaced by two counter-
  rotating plasma blobs with a small aim dot in the middle.
- **Custom sky** — recolours the sky dome and the sunrise/sunset band by
  writing into `SkyRenderState`, and blends distance fog toward the horizon so
  terrain doesn't end in a seam.

Every visual takes its accent colour from the active theme
(Midnight, Blood Moon, Aurora, Cyber, Sakura, Monochrome, or Custom), editable
live in the Client section.

---

## Media card

Vitrax talks to the OS media stack through a small JNI library — no
subprocesses, no `playerctl`, no Node.

| Platform | Backend |
| --- | --- |
| Linux | MPRIS over D-Bus (`libdbus`) |
| Windows | System Media Transport Controls (C++/WinRT) |
| macOS | MediaRemote via `dlopen` (Now Playing) |

The library is polled on a background thread, so a slow or absent media service
never stalls the game. If nothing is playing, the card simply hides.

### Cross-platform builds

Only the **host** backend is compiled, and it is staged into the jar under
`native/<os>/`. To ship another OS, build the jar on that OS:

```bash
./gradlew build          # Linux → native/linux/libvitrax_media.so
```

Native dependencies: Linux needs `libdbus-1-dev`; Windows needs the Windows SDK
(C++/WinRT); macOS needs the Xcode command line tools.

---

## Building from source

### Prerequisites

| Tool | Why |
| --- | --- |
| **JDK 21 or newer** | `build.gradle` targets Java 21. A newer JDK is fine; Gradle compiles down to 21. |
| **CMake 3.16+** | Builds the native media bridge. |
| **A C/C++ toolchain** | `gcc`/`clang` on Linux/macOS, MSVC (Build Tools) on Windows. |
| **`libdbus-1-dev`** *(Linux only)* | The MPRIS backend links against D-Bus. |

Gradle itself is not required — the wrapper is committed, so it downloads the
right version on first run.

Linux (Debian/Ubuntu):

```bash
sudo apt install openjdk-21-jdk cmake build-essential pkg-config libdbus-1-dev
```

Fedora:

```bash
sudo dnf install java-21-openjdk-devel cmake gcc gcc-c++ pkgconf-pkg-config dbus-devel
```

macOS (Homebrew):

```bash
brew install openjdk@21 cmake
```

Windows: install a JDK 21, CMake, and **Visual Studio Build Tools** with the
"Desktop development with C++" workload. Run the commands below from
**Developer PowerShell for VS**.

### Build

```bash
git clone https://github.com/tokarski616-cloud/vitrax
cd vitrax

./gradlew build
```

On Windows use `gradlew.bat build`.

The output jar is at:

```
build/libs/vitrax-1.0.0.jar
```

That single jar contains the compiled mod **and** the native media library for
the platform you built on. It is what you drop into `.minecraft/mods`.

First build is slow (Loom downloads and remaps Minecraft); later builds are
seconds.

### Run a development client

```bash
./gradlew runClient
```

This launches a real Minecraft 1.21.11 client with the mod loaded, using the
`run/` directory as its game folder. Useful flags:

```bash
./gradlew runClient --info          # verbose logging
./gradlew clean build               # full rebuild after native changes
```

### Common build problems

| Symptom | Cause / fix |
| --- | --- |
| `CMake was not found` | Install CMake and make sure it is on `PATH`. |
| `Could NOT find JNI` | CMake cannot locate your JDK. Set `JAVA_HOME` to the JDK (not a JRE) and rebuild. |
| `dbus-1 not found` | Linux only: install `libdbus-1-dev` / `dbus-devel`. |
| `Unsupported class file major version` | Gradle is running on an old JDK. Point `JAVA_HOME` at JDK 21+. |
| Build works, media card is empty | Expected if nothing is playing; the card hides itself. On Linux check `playerctl status` in a terminal. |

### Shipping a release jar

The jar only carries the native library for the OS it was built on. To offer
all three platforms, build once on each OS and publish all three jars, or
rename them per platform:

```
vitrax-1.0.0-linux.jar     # built on Linux   -> native/linux/libvitrax_media.so
vitrax-1.0.0-windows.jar   # built on Windows -> native/windows/vitrax_media.dll
vitrax-1.0.0-macos.jar     # built on macOS   -> native/macos/libvitrax_media.dylib
```

Everything else in the jar is identical, so users just pick the one matching
their OS.

## Self-destruct

The **SelfDestruct** module disables every module, clears the config, and
optionally deletes Vitrax's own files. It deliberately does **not** delete the
currently running jar — the JVM holds the file open, and deleting it is a
reliable way to corrupt a running game. Instead it writes
`vitrax/uninstall-vitrax.txt` with the exact path to remove after you quit.

## Notes

- Single-player. Vitrax makes no attempt to hide from or bypass anti-cheat, and
  using it on servers that forbid client mods is against their rules.
- Aim helpers operate on your own client's input and target data; they are not
  a guarantee of hits through walls or beyond reach.

## License

MIT — see [LICENSE](LICENSE).
