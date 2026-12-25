<p align="center">
  <img src="publish/logo.png" width="160" alt="Resource Reload Guard: Detent icon">
</p>

# Resource Reload Guard: Detent

**Resource Reload Guard: Detent** is a client-side Minecraft **1.16.5** mod (Fabric & Forge) ported from [liquidcatmofu/Resource-Reload-Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard).

Reloading client resources can take several minutes in large modpacks and may cause long garbage-collection pauses, hangs, or crashes. This mod does not make resource loading faster. Instead, it acts as a mechanical detent on known user actions so an expensive reload does not begin accidentally or unnecessarily.

Repository: [U15383319/resource-reload-guard-detent](https://github.com/U15383319/resource-reload-guard-detent)

## Supported environments

Client-side only, targeting **Minecraft 1.16.5** (Java 8 bytecode — compatible with Java 8 and Java 11+ launchers):

- **Fabric** (Fabric API `0.42.0+1.16` required)
- **Forge** (`1.16.5-36.2.x`)

## Features

### Resource packs

- Detects enabled, disabled, and reordered packs.
- Skips applying a selection when the pack IDs and order are unchanged.
- Leaves world Data Pack selection screens untouched.
- Lets you return to editing without losing the current selection.
- Can discard the selection and restore the state from before the screen was opened.
- Can apply now or save the selection for the next launch.

### Language

- Skips the reload when the selected language is unchanged.
- Shows the current and selected languages before applying.
- Can apply now or save the language for the next launch.

### Mipmap levels

- Detects a mipmap-level change before leaving Video Settings without directly accessing `VideoSettingsScreen.oldMipmaps` (safe alongside OptiFine).
- Can return to Video Settings, discard only the mipmap change, defer it until the next launch, or apply it now.
- Reloads client textures only when **Apply now** is selected.

### Safety measures

- Dangerous actions never receive initial focus.
- `Esc` always returns to a safe screen.
- Dangerous buttons remain disabled until both the configured number of client ticks and the equivalent monotonic time have elapsed.
- Initial loading, mod-initiated reloads, server resource packs, recovery reloads, and reloads of unknown origin are not globally cancelled.

### F3+T

- Stops the vanilla reload before it starts.
- Runs it only after explicit confirmation.
- Prevents duplicate prompts and reloads caused by key repeat.
- Rejects additional user requests while a reload is active.

### Languages

- English (`en_us`)
- Simplified Chinese (`zh_cn`)
- Japanese (`ja_jp`)

## Configuration

A commented TOML file is generated on first launch:

```text
config/resource_reload_guard.toml
```

| Key | Default | Description |
| --- | --- | --- |
| `debugKeyPolicy` | `CONFIRM` | Policy for F3+T |
| `resourcePackPolicy` | `CONFIRM` | Policy for resource-pack changes |
| `languagePolicy` | `CONFIRM` | Policy for language changes |
| `mipmapPolicy` | `CONFIRM` | Policy for mipmap-level changes |
| `skipUnchangedResourcePackApply` | `true` | Skip unchanged pack selections |
| `allowDeferredResourcePackApply` | `true` | Allow pack changes to be deferred |
| `allowDeferredLanguageApply` | `true` | Allow language changes to be deferred |
| `allowDeferredMipmapApply` | `true` | Allow mipmap changes to be deferred |
| `blockUserRequestsWhileReloading` | `true` | Reject additional guarded requests during reloads |
| `dangerousButtonDelayTicks` | `20` | Delay before dangerous buttons become active |
| `showLoadedModCount` | `true` | Show the loaded mod count as context |
| `largeEnvironmentWarningThreshold` | `200` | Mod-count threshold for a non-blocking warning |

Available policy values are `ALLOW`, `CONFIRM`, `BLOCK`, and `RESTART_ONLY`.

## Mod compatibility notes

- **OptiFine**: Safe to install together without crashing (`VideoSettingsScreen` is not modified by Mixin). OptiFine moves Mipmap Levels to its own Quality Settings screen, which is outside this mod's Video Settings guard.
- **Sodium / Rubidium / Magnesium / Embeddium**: Safe to install together; their custom video settings menu already uses an explicit Apply button.
- **Language Reload / FastLanguage**: Compatible; if language switching is already instant, you may set `languagePolicy = "ALLOW"`.
- **ModernFix**: Compatible and complementary.

## Building & Testing

Run Gradle with JDK 17 or 21 (artifacts compile targeting Java 8 bytecode):

```powershell
.\gradlew.bat clean build
```

Run automated live client self-tests (requires a Java 11 toolchain):

```powershell
.\gradlew.bat :fabric:runClientSelfTest
.\gradlew.bat :forge:runClientSelfTest
```

Release artifacts are generated in `fabric/build/libs` and `forge/build/libs`.

## License and credits

Based on [Resource-Reload-Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard) by [LiquidCatMofu](https://github.com/liquidcatmofu), Copyright © 2026 LiquidCatMofu.

Minecraft 1.16.5 port (`Resource Reload Guard: Detent`) by [U15383319](https://github.com/U15383319).

Licensed under the [MIT License](LICENSE).
