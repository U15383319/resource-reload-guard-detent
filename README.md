<p align="center">
  <img src="publish/logo.png" width="160" alt="Resource Reload Guard: Detent icon">
</p>

# Resource Reload Guard: Detent (Minecraft 1.12.2)

**Resource Reload Guard: Detent** is a client-side Minecraft **1.12.2** mod (Forge / Cleanroom Loader) ported from [liquidcatmofu/Resource-Reload-Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard). (See the `1.16.5` and `main` branches for Minecraft 1.16.5 and 1.18.2.)

Reloading client resources in large 1.12.2 modpacks can freeze the client for several minutes or cause crashes. This mod does not rewrite the reload pipeline; instead, it places a confirmation lock ("detent") in front of known user-triggered reloads so you never start an expensive reload accidentally.

Repository: [U15383319/resource-reload-guard-detent](https://github.com/U15383319/resource-reload-guard-detent)

## Requirements

- **Minecraft:** `1.12.2` (client-side only; safe to join servers without installing on the server)
- **Loader:** Forge `14.23.5.2859+` (Java 8) or **Cleanroom Loader** (Java 21+)
- **MixinBooter:** `10.0+` (recommended `11.x`; built-in on Cleanroom Loader)

## Features

- **Resource packs (`GuiScreenResourcePacks`)**: Detects enabled, disabled, and reordered packs; skips reload when unchanged; supports **Back to editing**, **Discard changes**, **Apply on next launch**, and **Apply now**.
- **Language (`GuiLanguage`)**: Upgrades 1.12.2's instant click-to-reload list to modern select-first behavior — clicking a language row only highlights your pending selection, and the guard confirmation opens when clicking **Done** (skipping if unchanged; supports **Back to languages**, **Apply on next launch**, and **Apply now**).
- **Mipmap levels (`GuiVideoSettings`)**: Detects mipmap changes before leaving Video Settings without directly mixing into `GuiVideoSettings` (safe alongside OptiFine 1.12.2); prevents Forge's automatic `needsBlockModelRefresh` reload until confirmed.
- **F3+T (`Minecraft.processKeyF3`)**: Stops vanilla `refreshResources()` before it starts, shows loaded mod count and large-modpack warning, and requires delayed confirmation.
- **Safety measures**: Dangerous buttons start disabled for the configured tick + monotonic-time delay, `Esc` always returns safely, and busy reloads block duplicate user requests.
- **Languages**: English (`en_us`), Simplified Chinese (`zh_cn`), Japanese (`ja_jp`).

## Configuration

Generated on first launch at `config/resource_reload_guard.toml` (same schema as the 1.16.5 / 1.18.2 ports).

## Building

Built with CleanroomMC's RetroFuturaGradle (`TemplateDevEnv`, Java 8 bytecode output):

```powershell
.\gradlew.bat clean build
```

## License and credits

Based on [Resource-Reload-Guard](https://github.com/liquidcatmofu/Resource-Reload-Guard) by [LiquidCatMofu](https://github.com/liquidcatmofu), Copyright © 2026 LiquidCatMofu.

Minecraft 1.12.2 port (`Resource Reload Guard: Detent`) by [U15383319](https://github.com/U15383319).

Licensed under the [MIT License](LICENSE).
