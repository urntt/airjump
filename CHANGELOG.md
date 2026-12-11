# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Each version carries the targeted Minecraft version as build metadata, for example `1.0.0+26.3`.

## [Unreleased]

## [1.2.1+26.4] - 2026-12-11

### Changed

- Update to Minecraft 26.4.

### Fixed

- In OneConfig mode, changes made with the toggle key are saved to OneConfig's file right away. Before, they were only saved once OneConfig saved for another reason, such as when its screen was closed.
- The tooltip of OneConfig mode on the configuration screen no longer runs off the top of the screen in small windows. Its description is shorter.

## [1.2.0+26.3] - 2026-12-05

### Added

- Add a configuration mode as the first button of the configuration screen. **Disabled** turns air jumps off and makes the toggle key change nothing, **Custom** uses the mod's own settings, and **OneConfig** uses the setting in OneConfig.
- Add optional [OneConfig](https://modrinth.com/mod/oneconfig) support. OneConfig manages whether air jumps are on, off by default: click the name bar of airjump's card in OneConfig's mod list, which turns blue while it is on, or use **Enable** in the card's right-click menu. It has no defaults, reset rules, or multiplayer settings: once airjump is enabled there, air jumps apply in singleplayer and on every server, and OneConfig profiles take the place of server lists. In OneConfig mode, the toggle key changes OneConfig's setting, and the card follows it.

### Changed

- Air jumps are now off until you turn them on, and the singleplayer and server defaults are off too. Configuration files from earlier versions keep their saved values.
- Until a configuration mode is chosen, OneConfig mode applies when OneConfig is installed, and custom mode otherwise. Settings from earlier versions are kept.
- The configuration screen shows two settings per row where a section has two, and only lets you change them in custom mode. In the other modes it shows the values that apply.
- The multiplayer mode setting is now labeled "Multiplayer Mode", next to the new "Mode" button.
- New mod icon: a figure leaping off a ring of air.

## [1.1.0+26.3] - 2026-10-02

### Added

- Add a configuration screen built from vanilla widgets, with a setting for whether air jumps are enabled, separate defaults for singleplayer worlds and allowed servers, and options to reset to the default on world exit or game exit. Settings are saved to `config/airjump.json`.
- Add multiplayer modes (disabled, whitelist, blacklist) and a server list screen for editing the addresses they use.
- Add "Toggle Air Jump" and "Open airjump Settings" key bindings, both unbound by default. The toggle key shows the new state on the action bar.
- Open the configuration screen from Mod Menu, which is optional.

### Changed

- Air jumps are now disabled on multiplayer servers by default. To use them on a server, choose the whitelist or blacklist mode on the configuration screen.

## [1.0.0+26.3] - 2026-10-02

### Added

- Jump in mid-air by pressing the jump key while holding the Air Jump Modifier key, bound to `R` by default. Air jumps are unlimited, each key press performs one, and holding the jump key does not repeat them. The jump key can be bound to a keyboard key or a mouse button.
- Add English and Simplified Chinese translations.
