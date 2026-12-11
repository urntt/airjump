# AGENTS.md

Instructions for AI coding agents working in this repository. `CLAUDE.md` imports this file, so keep all agent guidance here.

## Project

`airjump` is a client-side [Fabric](https://fabricmc.net/) mod for Minecraft: Java Edition that lets the local player jump in mid-air.

The air jump behavior comes from the archived [urntt/nojumpdelay-legacy](https://github.com/urntt/nojumpdelay-legacy), which bundled it with the jump cooldown removal; the cooldown removal now lives in [urntt/nojumpdelay](https://github.com/urntt/nojumpdelay). The legacy repository may be consulted for its air jump behavior. Do not copy its build configuration, which predates the current Fabric template, or its package layout.

## Project decisions

These decisions are settled. Do not deviate from them without the user's explicit approval.

### Minecraft and toolchain

- Development started on Minecraft 26.3 with Java 25. `gradle.properties` is the single source of truth for the mod, Minecraft, Fabric Loader, Loom, Fabric API, and Java versions. `build.gradle`, `fabric.mod.json`, the mixin config, and the CI workflows read them from there; do not restate them elsewhere.
- Follow the latest official Fabric template ([FabricMC/fabric-example-mod](https://github.com/FabricMC/fabric-example-mod), also available from the [template generator](https://fabricmc.net/develop/template/)): the `net.fabricmc.fabric-loom` Gradle plugin, Mojang's official names with no `mappings` dependency, and `implementation` (not `modImplementation`) for dependencies. Do not use Yarn.
- Pin `loom_version` to a release version instead of the template's `-SNAPSHOT`, so builds are reproducible.
- Target only the latest stable (release) Minecraft version. Updates, fixes, and new features are always developed against it. Snapshots, pre-releases, and release candidates are not supported targets.
- Do not maintain older Minecraft versions and do not set up multi-version builds (no per-version branches, no Stonecutter or other preprocessors). When a new stable version is released, port the mod to it and drop the previous one.

### Identity

| Item | Value |
| --- | --- |
| Mod ID | `airjump` |
| Display name | `airjump` |
| Maven group | `com.urntt` |
| Base package | `com.urntt.airjump` |
| Version format | `<SemVer>+<Minecraft version>`, for example `1.0.0+26.3` |
| License | MIT |

The mod version itself follows [Semantic Versioning](https://semver.org/); the `+<Minecraft version>` suffix is build metadata naming the Minecraft version the build targets. Version numbers start at `1.0.0`.

### Distribution

- Releases are published only as GitHub Releases. Do not publish to Modrinth, CurseForge, or any other mod platform, and do not add publishing tooling for them.
- `README.md` must clearly warn that this is a movement modification: it may conflict with server anti-cheat systems, and using it in multiplayer may get the player set back, kicked, or banned. It must also state that the mod is disabled in multiplayer by default.

### Scope and behavior

- Client-only: `fabric.mod.json` declares `"environment": "client"`. There is no server-side component and no networking.
- The mod only adds air jumps. Other movement features are out of scope; in particular, removing the jump cooldown belongs to nojumpdelay, and the mod must not change fall damage or add flight.
- Only the local player (`LocalPlayer`) is affected. Every other entity, including other players and mobs simulated on the client, stays vanilla.
- The air jump behaves exactly like the legacy mod's, apart from the mouse support and the configuration below, which the user asked for. Do not change it, for example by adding conditions or detecting presses differently, without the user's explicit approval:
  - Every keyboard event is handled before vanilla processes it. When the event is a press of the jump key (not a key repeat or release), no screen is open, the player is not on the ground, the **Air Jump Modifier** key (default `R`) is held, and `AirJumpController` reports the feature active, the player immediately performs one vanilla jump (`LivingEntity.jumpFromGround()`), so jump boost and sprint jumping work as usual.
  - The number of air jumps is unlimited. Holding the jump key does not repeat air jumps.
  - There are no other conditions: water, lava, climbing, flying, gliding with an elytra, and riding do not prevent air jumps.
  - Mouse button events are handled the same way, so a jump key bound to a mouse button triggers air jumps too. The legacy mod only handled keyboard events; the user asked for this extension. Mouse buttons send no repeat events, so each press counts.
- Unbinding the modifier key disables air jumps. Vanilla saves the key binding in `options.txt`.
- The configuration follows [urntt/noclip](https://github.com/urntt/noclip) (1.2.0), whose configuration grew out of [urntt/nojumpdelay](https://github.com/urntt/nojumpdelay)'s; changes to one should be considered for the others. airjump has a single behavior setting, the main toggle, so it has no equivalent of noclip's `Toggle` enum.
- Configuration mode, shown as the first button of the configuration screen:
  - Disabled: air jumps are never active, and the toggle key changes nothing and says so on the action bar.
  - Custom: the mod's own settings apply: the main toggle and the scene rules (the scene defaults, the reset rules, the multiplayer mode, and the server list).
  - OneConfig: the main toggle registered with OneConfig applies. It is off by default and has no scene rules: once it is on, air jumps apply in singleplayer and on every server, and OneConfig's profiles take the place of server lists. In OneConfig's mod list, the name bar at the bottom of the mod's card switches the toggle and is blue while it is on, and the menu that opens on a right-click on the card offers it as "Enable" and "Disable" (verified with OneConfig 1.8.0, 1.10.4 and 1.11.2); the toggle key changes the same toggle, and the card follows it; the mod's own OneConfig page has no options, so the "Open in OneConfig" button opens the mod list. The mod's own screen shows the toggle greyed out with the value OneConfig applies, without the defaults, reset and multiplayer sections, and the mode button's tooltip repeats the multiplayer warning. This mode is only offered when OneConfig is installed.
  - The mode is stored only once the player picks one with the mode button. Until then, OneConfig mode applies while OneConfig is installed and Custom mode otherwise; a configuration file from 1.1.0 or earlier keeps its settings and has no chosen mode. If the configuration file selects OneConfig mode but OneConfig is missing, the mod behaves as in Custom mode and keeps the saved mode until the player changes it.
- `AirJumpController` is the single owner of whether air jumps are active: the main toggle is on and the current scene (singleplayer or a multiplayer server, determined on join) is allowed. It reads the settings of the configuration mode through suppliers, so the logic game test can give it any settings. Settings without scene rules (OneConfig's) allow every scene and reset nothing.
- The main toggle is off by default, in custom mode and in OneConfig mode; the user decided this explicitly. The scene rules in the next four points (`SceneRules`) exist only in custom mode. Defaults depend on the scene: a singleplayer default (worlds hosted by this client, including ones opened to LAN) and a server default (servers the multiplayer mode allows). Both are off by default.
- Reset rules restore the scene's default when the player joins an allowed scene: "reset on world exit" for every world, and "reset on game exit" for the first allowed world after the game starts. Both are off by default. Resets happen on join so that they use the next scene's default and still work after a crash.
- The multiplayer mode is a hard limit: `DISABLED` (the default) rules out every server, `WHITELIST` allows only servers in the server list, and `BLACKLIST` allows every server except those in it. On a ruled-out server air jumps stay off and the toggle key only reports that the mod is disabled there. Joining another player's LAN world or a Realm counts as multiplayer.
- Server list entries match the connected address by host (case-insensitive, after IDN conversion, and required to be a valid domain name or IP address) and by port only when the entry specifies one.
- A key binding, unbound by default, toggles the main toggle of the configuration mode (the mod's own in custom mode, OneConfig's in OneConfig mode), shows the new state on the action bar, and saves it; in disabled mode it changes nothing. A further key binding, also unbound by default, opens the configuration screen. Their names (`key.airjump.toggle`, `key.airjump.open_settings`) stay as they are, so players keep their bindings.
- The configuration screen is built from vanilla widgets and opens through Mod Menu, the "open settings" key binding, and the "Open original menu" item on the mod's OneConfig page. Settings are laid out under section headers, two per row where a section has two.

### Localization

- All user-facing text, including key binding names, the key binding category, action bar messages, and the configuration screen, uses translation keys. `SettingKeys` holds the settings' keys as compile-time constants, so OneConfig's annotations can use them. Never hard-code display strings.
- Provide translations for `en_us` and `zh_cn`, and keep both complete whenever a translation key is added or changed.

### Dependencies

- Required: Fabric Loader and Fabric API.
- Optional: Mod Menu, declared under `suggests` in `fabric.mod.json`. The mod must load and work normally without it, so Mod Menu classes may only be referenced from the Mod Menu entrypoint.
- Optional: [OneConfig](https://modrinth.com/mod/oneconfig), approved by the user (by asking for noclip's configuration) and declared under `suggests`. The build only compiles against its API (`clientCompileOnly`); it is never bundled. OneConfig classes may only be referenced from the `com.urntt.airjump.compat.oneconfig` package, which OneConfig reaches through its `oneconfig:config` entrypoint, so the mod loads and works normally without it. The rest of the mod reaches it only through `compat.OneConfigBridge`.
- The mod's own configuration is hand-written without a config library: a JSON file in the Fabric config directory, serialized with Gson (bundled with Minecraft). Any configuration screen uses vanilla widgets.
- Test-only: OneConfig and its dependencies (Fabric Language Kotlin, PolyCompose), from the Modrinth Maven repository at the Modrinth version ids in `gradle.properties` next to `oneconfig_version`, are loaded into the development client only with `-PoneConfigRuntime=true`. Update the ids together with `oneconfig_version`.
- Do not add other dependencies without the user's explicit approval.

### Implementation

- Language: Java only.
- Source sets: `src/main` holds only `fabric.mod.json` and the icon. All code and client resources live in `src/client`, and the client game tests live in `src/gametest`.
- The icon follows those of noclip and the user's other mods: the same hair clip, with a figure leaping off a ring of air in place of their pictogram. Its source is `art/icon.svg`. `src/main/resources/assets/airjump/icon.png` is rendered from it at 512 x 512 pixels with a transparent background; render it again whenever the SVG changes.
- Mixins: Fabric API has no event for in-game key presses, so, like the legacy mod, `KeyboardHandlerMixin` injects at the head of `KeyboardHandler.keyPress` to see each keyboard event, and `MouseHandlerMixin` does the same at the head of `MouseHandler.onButton` for mouse buttons. Both pass the event to the same air jump logic in `AirJumpClient`. Prefer Fabric API events over new mixins. If another mixin becomes necessary, prefer the MixinExtras injectors bundled with Fabric Loader (for example `@ModifyExpressionValue` and `@WrapOperation`) over `@Redirect` and `@Overwrite`, to stay compatible with other mods and keep porting work small. The game tests carry test-only mixins of their own in `src/gametest` (`airjump.gametest.mixins.json`), which never ship in the mod.
- OneConfig settings are written through their property in the config tree (`getTree().getProp(...).setAs(...)`), never by assigning the field: OneConfig's card and menus only follow changes made through the property. The property does not write OneConfig's file until OneConfig next saves for another reason, such as its screen closing, so `save()` follows every change. `ModToggles.setEnabled` manages OneConfig's own list of disabled mods and does not reach a `@MasterToggle`.

### Testing

- The client game tests in `src/gametest` measure air jumps by how high the player gets (`GameTestSupport`). They cover the address matching, the configuration defaults, modes and upgrades, and the controller's rules (`AirJumpLogicGameTest`); the configuration modes and screens (`AirJumpConfigScreenGameTest`); the default modifier key binding, air jumps (they need the modifier key, are not limited to one, are not repeated by key repeat events, and work with the jump key bound to a mouse button), the toggle key in each configuration mode, the settings key, and reset on world exit in singleplayer (`AirJumpClientGameTest`); and each multiplayer mode on a local dedicated server (`AirJumpMultiplayerGameTest`). Keep them passing and extend them when behavior changes.
- The run directory starts empty, so `AirJumpConfigScreenGameTest` runs before the tests that join a world to see the configuration without a chosen mode. It leaves custom mode selected, and the world tests select custom mode themselves.
- OneConfig stores its settings in the same config directory as the mod's own `airjump.json` and watches its files, so its config file must keep a different name (`airjump-oneconfig.json`).
- In OneConfig mode, `AirJumpClientGameTest` takes a screenshot of OneConfig's mod list after the toggle key turns the toggle on and again after it turns it off, and checks that an area the size of the card's name bar is OneConfig's blue in the first and grey in the second. Before each screenshot it checks that OneConfig's file holds the new state: closing OneConfig's screen saves, which would hide a missing `save()`. The check does not depend on the mod icon, but it does depend on OneConfig's look: if it fails after a OneConfig update, look at the screenshots to tell a changed look from a card that no longer follows the toggle.
- `AirJumpConfigScreenGameTest` hovers every widget that has a tooltip on the configuration screen, in each configuration mode (and, without OneConfig, with OneConfig mode stored but missing) and in both languages, and checks that the whole tooltip lies inside the 854 x 480 window the tests run in, the smallest the game allows. A test-only mixin (`GuiGraphicsExtractorMixin`) records where vanilla draws each tooltip, and the check compares its line count with the hovered widget's own tooltip. It keeps screenshots of the mode and multiplayer mode tooltips. Keep tooltips short enough to pass it; English is usually the longest.
- Inactive vanilla buttons show a greyed copy of their label, so tests find buttons by the translation key of their label, not by comparing labels.
- Run the client game tests twice: without extra mods and with `-PoneConfigRuntime=true`, which also checks OneConfig mode; CI does both. With OneConfig loaded, a failing test crashes the game but the process does not exit, so a failing run only ends at its timeout: `timeout-minutes` in CI, and run it under `timeout` locally.
- The dedicated server needs `eula = true` in the `configureTests` block of `build.gradle`; it accepts the Minecraft EULA only for that local test server.
- After porting to a new Minecraft version, run the client game tests. A successful build does not prove that the mod still has the intended effect.
- `README.md` describes how to run them, including on a headless machine.

### CI, releases, and changelog

- GitHub Actions (`.github/workflows/build.yml`) builds the project and runs the client game tests on every push and pull request, once without extra mods and once with `-PoneConfigRuntime=true`. Both workflows cache Gradle's dependencies, because Maven Central rate-limits GitHub's runners. The cache key covers the Gradle files and `gradle.properties` without `mod_version`, so a release commit reuses the cache of the commit before it.
- Maintain `CHANGELOG.md` following [Keep a Changelog](https://keepachangelog.com/). Record every user-visible change under `Unreleased` in the same change that introduces it.
- `.github/workflows/release.yml` builds the mod and publishes a GitHub Release for the project version, with the jar attached and the matching `CHANGELOG.md` section as release notes. It runs when a tag `v<version>` (for example `v1.0.0+26.3`) is pushed, or when started manually on a branch, in which case it creates that tag on the branch's latest commit. It fails if a pushed tag does not match the project version, if the changelog has no section for the version, or if the release already exists.
- Release only when the user asks. To release, set `mod_version` in `gradle.properties`, rename `Unreleased` in `CHANGELOG.md` to `[<version>] - <YYYY-MM-DD>` above a new empty `Unreleased` section, commit, and push. Then start the release workflow on `main`. Claude Code cloud sessions cannot push tags, so start the workflow through the GitHub Actions API instead.

## Engineering principles

- Fix root causes, not symptoms. Diagnose the underlying cause before implementing a permanent fix. If an immediate mitigation is necessary, treat it as temporary and follow through with a root-cause fix.
- Prefer configuration-driven design for values that are expected to vary by environment, deployment, or product requirements. Avoid unexplained or duplicated magic values, but do not introduce configuration where a well-named constant is the clearer source of truth.
- Preserve a single source of truth and clear ownership for data, state, configuration, business logic, and authoritative documentation. Avoid duplicating canonical information across multiple locations.
- Do not maintain parallel legacy and replacement implementations without an explicit migration and removal plan.

## Documentation

- Keep documentation aligned with the code. When a code change affects documented behavior, APIs, architecture, configuration, workflows, or usage, update the relevant documentation in the same change.
- Keep each document's responsibility clear. For example, use `README.md` for project overview and usage, and `VISION.md` for product direction, architectural principles, or long-term decisions.
- Always specify a language identifier for fenced code blocks in Markdown.

## Language

- Communicate with the user in Chinese, including explanations, progress updates, and user-facing planning.
- Use English for development artifacts, including source code, comments, docstrings, documentation, READMEs, Git branch names, commit messages, and other deliverables intended to live in the repository.

## Git

- Do not change or override the Git author or committer identity. When an identity must be configured for commits created during the task, use:
  - Name: `urntt`
  - Email: `urntts@gmail.com`
- Do all actions on the user's behalf. Do not rewrite existing commit authorship unless explicitly requested. Do not add `Co-Authored-By` trailers or session links to commit messages or pull request descriptions.
- Develop on `main` and push directly to it. Branches and pull requests are not required.
- Because changes land on `main` without review, make sure `./gradlew build` and the client game tests pass locally before pushing.
- If a branch is used, give it a category-based prefix that reflects the purpose of the change, such as `feat/`, `fix/`, `refactor/`, `docs/`, `test/`, or `chore/`.
- Follow the [Conventional Commits](https://www.conventionalcommits.org/) specification for commit messages.
