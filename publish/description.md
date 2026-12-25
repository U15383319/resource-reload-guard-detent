# Resource Reload Guard: Detent

**Resource Reload Guard: Detent** is a lightweight, client-side **Minecraft 1.12.2, 1.16.5 & 1.18.2** mod for **Fabric** (1.16.5/1.18.2) and **Forge / Cleanroom** (1.12.2/1.16.5/1.18.2) that prevents accidental or unnecessary client resource reloads.

In large modded environments, triggering a resource reload can freeze the client for several minutes or cause out-of-memory crashes. Instead of modifying the reload pipeline itself, **Detent** places a safe confirmation lock ("detent") in front of known user-triggered reload actions—so you never start an expensive reload by mistake.

> **Port Notice:** This project is an independent Minecraft 1.12.2 / 1.16.5 / 1.18.2 port based on [Resource Reload Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard) by **LiquidCatMofu** (MIT License).

---

## Features

### Resource Packs
- Detects enabled, disabled, and reordered resource packs before applying.
- Automatically skips reloading when the pack list and order have not changed.
- Leaves world **Data Pack** screens untouched.
- Offers **Back to editing**, **Discard changes**, **Apply on next launch**, and **Apply now**.

### Language Selection
- Skips reloading when the selected language is unchanged.
- Shows the current and target language before applying.
- Restores your pending selection when returning to the Language screen.
- Supports **Apply on next launch** (saves to `options.txt` without reloading now).

### Mipmap Levels (Video Settings)
- Detects mipmap-level changes when leaving Video Settings before vanilla starts a texture reload.
- Offers **Back to video settings**, **Discard mipmap change**, **Apply on next launch**, and **Apply now**.
- Tracks changes without directly mixing into `VideoSettingsScreen.oldMipmaps`, preventing crashes with mods that replace Video Settings.

### F3+T Debug Reload
- Intercepts `F3+T` before the vanilla reload starts.
- Prevents duplicate prompts caused by key repeat.
- Displays loaded mod count and an informational warning for large modpacks.

### Built-in Safety Measures
- **Safe initial focus:** Dangerous actions (*Apply now* / *Start reload*) never receive initial focus.
- **Delay lock:** Dangerous buttons stay disabled until both the configured client ticks and equivalent wall-clock time have elapsed.
- **Safe escape:** Pressing `Esc` always cancels back to a safe screen.
- **Busy protection:** Rejects additional guarded requests while a reload is already running.
- **Non-intrusive:** Startup loading, mod-initiated reloads, server resource packs, and recovery reloads are never globally blocked.

### Included Languages
- English (`en_us`)
- Simplified Chinese (`zh_cn`)
- Japanese (`ja_jp`)

---

## Requirements

- **Minecraft:** `1.12.2`, `1.16.5`, or `1.18.2` (client-side only; safe to join vanilla or modded servers without installing on the server)
- **Java:** Java 8+ for `1.12.2` / `1.16.5` (compatible with Forge Java 8, Java 11+, and Cleanroom Loader Java 21+); Java 17+ for `1.18.2`
- **1.12.2 Forge / Cleanroom:** Forge `14.23.5.2859+` + [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter) `10.0+` (built-in on Cleanroom Loader)
- **1.16.5 / 1.18.2 Fabric:** Fabric Loader `>=0.14.21` + [Fabric API](https://modrinth.com/mod/fabric-api) (`0.42.0+1.16` / `0.77.0+1.18.2`)
- **1.16.5 / 1.18.2 Forge:** Forge `1.16.5-36.2.x` or `1.18.2-40.2.x`

---

## Configuration

A commented TOML file is automatically generated on first launch at:

```text
config/resource_reload_guard.toml
```

| Key | Default | Description |
| --- | --- | --- |
| `debugKeyPolicy` | `"CONFIRM"` | Policy for `F3+T` |
| `resourcePackPolicy` | `"CONFIRM"` | Policy for resource-pack changes |
| `languagePolicy` | `"CONFIRM"` | Policy for language changes |
| `mipmapPolicy` | `"CONFIRM"` | Policy for mipmap-level changes |
| `skipUnchangedResourcePackApply` | `true` | Skip applying unchanged pack selections |
| `allowDeferredResourcePackApply` | `true` | Show the *Apply on next launch* option for resource packs |
| `allowDeferredLanguageApply` | `true` | Show the *Apply on next launch* option for language changes |
| `allowDeferredMipmapApply` | `true` | Show the *Apply on next launch* option for mipmap changes |
| `blockUserRequestsWhileReloading` | `true` | Reject additional guarded requests during active reloads |
| `dangerousButtonDelayTicks` | `20` | Delay ticks (`0–200`) before dangerous buttons unlock |
| `showLoadedModCount` | `true` | Show the loaded mod count on the `F3+T` screen |
| `largeEnvironmentWarningThreshold` | `200` | Mod-count threshold for the non-blocking large-pack warning |

Supported policy values: `"ALLOW"`, `"CONFIRM"`, `"BLOCK"`, and `"RESTART_ONLY"`.

---

## Mod Compatibility

- **OptiFine:** Safe to use together without crashing (this mod does not inject into `VideoSettingsScreen`). Note that OptiFine moves Mipmap Levels to its own Quality Settings menu, which is outside this mod's mipmap guard.
- **Sodium / Rubidium / Magnesium / Embeddium:** Fully compatible (their video settings screens already require clicking Apply).
- **Language Reload / FastLanguage:** Compatible. If language reloads are already instant in your setup, you can set `languagePolicy = "ALLOW"`.
- **ModernFix:** Fully compatible and complementary.

---

## Credits & License

- Original mod: [Resource Reload Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard) by **LiquidCatMofu** (Copyright © 2026 LiquidCatMofu)
- 1.12.2, 1.16.5 & 1.18.2 Port (`Resource Reload Guard: Detent`): **U15383319** ([GitHub](https://github.com/U15383319/resource-reload-guard-detent))
- License: **MIT License**
