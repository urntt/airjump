# airjump

A simple client-side Fabric mod for Minecraft: Java Edition that lets you jump in mid-air.

Hold the **Air Jump Modifier** key and press jump while you are in the air to jump again, as high as a normal jump. There is no limit on how many times you can jump before landing. Only your own player is affected.

## Multiplayer warning

**This mod is disabled in multiplayer by default.** In custom mode, it stays off on every server until you allow servers in the multiplayer settings on its configuration screen. In OneConfig mode, airjump is off until you enable it in OneConfig, and then it applies on every server you join.

This mod changes player movement. Servers that run anti-cheat systems may detect it, which can get your movement set back, get you kicked, or get you banned, and using it may break a server's rules. Check each server's rules before joining with this mod enabled. Use it in multiplayer at your own risk.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Download the jar from this repository's [Releases](https://github.com/urntt/airjump/releases) page. Each release supports a single Minecraft version, shown after the `+` in its version number. For example, `1.0.0+26.3` is for Minecraft 26.3.
3. Put the jar into your `.minecraft/mods` folder.

[Mod Menu](https://modrinth.com/mod/modmenu) is optional. When installed, it opens the mod's configuration screen from its mod list.

[OneConfig](https://modrinth.com/mod/oneconfig) is optional. When installed, it can manage whether air jumps are on; see [Configuration modes](#configuration-modes).

## Usage

Air jumps are off until you turn them on, with the **Toggle Air Jump** key, on the configuration screen, or in OneConfig. In custom mode, they stay off on multiplayer servers until you allow them in the multiplayer settings.

- While holding **Air Jump Modifier** (`R` by default), press the jump key while you are off the ground to jump again right away. Each press is one air jump; holding the jump key down does not repeat it.
- An air jump is a normal vanilla jump, so Jump Boost and sprint jumping apply as usual.
- The jump key can be bound to a keyboard key or a mouse button.
- Air jumps do not reset fall damage. Every block you fall counts toward the damage you take when you land, including the distance you fell before each air jump.

The mod adds three key bindings in **Options → Controls → Key Binds**, in the **airjump** category:

- **Air Jump Modifier**, bound to `R` by default, is the key you hold while pressing jump. Unbinding it turns air jumps off.
- **Toggle Air Jump**, unbound by default, turns air jumps on or off in the current configuration mode and shows the new state on the action bar. On a server that the multiplayer settings rule out, it only shows that the mod is disabled there. In disabled mode it changes nothing and only shows that airjump is disabled in its settings.
- **Open airjump Settings**, unbound by default, opens the configuration screen. With Mod Menu installed, you can also open it from the mod list, and with OneConfig installed, from **Open original menu** in the menu of the mod's OneConfig page.

### Configuration modes

The first button on the configuration screen chooses where the settings come from:

| Mode | Meaning |
| --- | --- |
| Disabled | Air jumps are never active, and the toggle key changes nothing. |
| Custom | The settings on the mod's own configuration screen apply. |
| OneConfig | OneConfig decides whether air jumps are on. They are off by default: to turn them on, click the name bar at the bottom of airjump's card in OneConfig's mod list, which turns blue while airjump is enabled. **Enable** and **Disable** in the menu that opens when you right-click the card do the same. The **Toggle Air Jump** key changes the same setting, and the card follows it. OneConfig has no defaults, reset rules, or multiplayer settings: once you enable airjump there, air jumps apply in singleplayer and on every server you join. To use a different setting on some servers, use OneConfig profiles. The mod's own screen then shows the value OneConfig applies without letting you change it, and its **Open in OneConfig** button opens OneConfig's mod list. This mode is only offered when OneConfig is installed. |

Until you choose a mode, OneConfig mode applies when OneConfig is installed, and custom mode otherwise. Your choice is saved, and if you choose OneConfig mode and later remove OneConfig, the custom settings apply until you install it again or choose another mode.

### Settings

The mod's own settings are saved to `config/airjump.json` as soon as you change them. In OneConfig mode, OneConfig keeps its setting in `config/airjump-oneconfig.json`, and changes made with the toggle key are saved there right away.

| Setting | Default | Meaning |
| --- | --- | --- |
| Air Jump | Off | The current state, the same one the toggle key switches. |
| Singleplayer Default | Off | The state of Air Jump a reset restores in singleplayer worlds, including worlds you open to LAN. |
| Server Default | Off | The state of Air Jump a reset restores on servers that the multiplayer mode allows. |
| Reset on World Exit | Off | Every world starts from its default state instead of keeping the last state. |
| Reset on Game Exit | Off | After restarting the game, the first world where the mod is allowed starts from its default state. |
| Multiplayer Mode | Disabled | **Disabled**: never active on servers. **Whitelist**: active only on servers in the server list. **Blacklist**: active on all servers except those in the server list. |
| Server List | Empty | The addresses the whitelist and blacklist modes use. |

All settings except Air Jump only exist in custom mode.

The multiplayer mode is a hard limit: on a server it rules out, air jumps stay off whatever the current state is. Joining another player's LAN world or a Realm counts as multiplayer.

Server list entries are compared with the address you connect to, ignoring upper and lower case. An entry without a port, such as `mc.example.com`, matches the server on any port, while an entry with a port, such as `mc.example.com:25566`, matches only that port. The server list screen marks invalid addresses in red and does not save until they are fixed or removed.

## Development

Building requires the JDK version set by `java_version` in `gradle.properties`.

Build the mod:

```bash
./gradlew build
```

The jar is written to `build/libs/`.

Run the client game tests, which start Minecraft and check air jumps in singleplayer and on a local dedicated server, the key bindings, the configuration modes and settings screens, the reset rules, the multiplayer modes, and the saved configuration:

```bash
./gradlew runClientGameTest
```

Run them again with OneConfig and its dependencies (Fabric Language Kotlin and PolyCompose) loaded in the development client, which also checks OneConfig mode. Their Modrinth version ids are set next to `oneconfig_version` in `gradle.properties`:

```bash
./gradlew runClientGameTest -PoneConfigRuntime=true
```

The game tests need a display. On a headless Linux machine, run them under Xvfb with Mesa's Vulkan driver (`mesa-vulkan-drivers` on Ubuntu) installed. Xvfb offers no sRGB-capable OpenGL visuals, so the game renders with Vulkan on Mesa's lavapipe, a CPU device that the game only uses when the system property `renderpearl.vulkan.allowcpudevice` is set. `build.gradle` sets it for the client game test run only:

```bash
xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest
```

Screenshots taken by the tests are saved to `build/run/clientGameTest/screenshots/`.

The multiplayer tests start a local dedicated server, so the test setup in `build.gradle` accepts the [Minecraft EULA](https://aka.ms/MinecraftEULA) for that test server.

## License

[MIT](LICENSE)
