package com.urntt.airjump.gametest;

import static com.urntt.airjump.gametest.GameTestSupport.check;

import com.urntt.airjump.AirJumpController;
import com.urntt.airjump.Scene;
import com.urntt.airjump.ServerAddresses;
import com.urntt.airjump.compat.OneConfigBridge;
import com.urntt.airjump.config.AirJumpConfig;
import com.urntt.airjump.config.AirJumpValues;
import com.urntt.airjump.config.ConfigMode;
import com.urntt.airjump.config.EditableSettings;
import com.urntt.airjump.config.MultiplayerMode;
import com.urntt.airjump.config.SceneRules;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.jspecify.annotations.Nullable;

/**
 * Checks the address matching, the configuration, and the controller without a world. Each check uses its own
 * configuration file, so the game's configuration is left alone. Restarting the game is not possible in a game test,
 * so this is also where "reset on game exit" is covered. Most controllers here read the custom settings directly,
 * whatever the configuration mode, because a new file is in OneConfig mode while OneConfig is installed.
 */
@SuppressWarnings("UnstableApiUsage")
public final class AirJumpLogicGameTest implements FabricClientGameTest {
	private static final Scene SERVER_A = Scene.multiplayer("a.example.com");
	private static final Scene SERVER_B = Scene.multiplayer("b.example.com:25570");
	private static final Scene UNKNOWN_SERVER = Scene.multiplayer(null);

	@Override
	public void runTest(final ClientGameTestContext context) {
		Path directory = createTempDirectory();
		checkAddressMatching();
		checkDefaults(directory);
		checkUpgradeFromOlderConfig(directory);
		checkMultiplayerRules(directory);
		checkResetRules(directory);
		checkModes(directory);
		checkWithoutSceneRules();
		GameTestSupport.LOGGER.info("Logic checks passed");
	}

	private static void checkAddressMatching() {
		checkMatch("mc.example.com", "mc.example.com", true);
		checkMatch("MC.Example.com", "mc.example.COM:25565", true);
		checkMatch("mc.example.com", "mc.example.com:25566", true);
		checkMatch("mc.example.com:25565", "mc.example.com", true);
		checkMatch("mc.example.com:25566", "mc.example.com", false);
		checkMatch("mc.example.com", "play.example.com", false);
		checkMatch("  mc.example.com  ", "mc.example.com", true);
		checkMatch("192.168.1.5", "192.168.1.5:51234", true);
		checkMatch("[::1]:25565", "[::1]", true);
		checkMatch("::1", "[::1]:25570", true);
		checkMatch("bücher.example", "xn--bcher-kva.example", true);
		checkMatch("localhost", "localhost:41234", true);

		for (String valid : List.of("mc.example.com:25566", "localhost", "192.168.1.5", "[::1]:25565", "bücher.example")) {
			check(ServerAddresses.isValid(valid), "'" + valid + "' should be valid");
		}
		for (String invalid : List.of("", "   ", "mc.example.com:abc", "mc.example.com:99999", "[::1", "mc example.com",
				"not a host:port:x")) {
			check(!ServerAddresses.isValid(invalid), "'" + invalid + "' should be invalid");
		}
	}

	private static void checkMatch(final String entry, final String address, final boolean expected) {
		check(ServerAddresses.matches(entry, address) == expected,
				"'" + entry + "' should " + (expected ? "" : "not ") + "match '" + address + "'");
	}

	private static void checkDefaults(final Path directory) {
		AirJumpConfig config = AirJumpConfig.load(directory.resolve("defaults.json"));
		check(!config.isEnabled(), "air jumps should be off by default");
		SceneRules scene = config.sceneRules();
		check(!scene.singleplayerDefault(), "the singleplayer default should be off");
		check(!scene.multiplayerDefault(), "the server default should be off");
		check(!scene.resetOnWorldExit(), "reset on world exit should be off by default");
		check(!scene.resetOnGameExit(), "reset on game exit should be off by default");
		check(scene.multiplayerMode() == MultiplayerMode.DISABLED, "multiplayer should be disabled by default");
		check(scene.servers().isEmpty(), "the server list should be empty by default");
		check(AirJumpValues.copyOf(config).equals(AirJumpValues.DEFAULTS),
				"a new configuration should hold the defaults, was " + AirJumpValues.copyOf(config));
		check(Files.exists(directory.resolve("defaults.json")), "a missing config file should be created");
	}

	private static void checkUpgradeFromOlderConfig(final Path directory) {
		Path path = directory.resolve("upgrade.json");
		write(path, "{\"enabled\": true, \"singleplayerDefault\": true, \"multiplayerMode\": \"bogus\", "
				+ "\"servers\": [\" a.example.com \", \"\"]}");

		AirJumpConfig config = AirJumpConfig.load(path);
		check(config.storedMode() == null, "a file without a mode should count as no choice");
		check(config.isEnabled() && config.sceneRules().singleplayerDefault(), "existing settings should be kept");
		check(!config.sceneRules().multiplayerDefault(), "a missing setting should get its default");
		check(config.multiplayerMode() == MultiplayerMode.DISABLED, "an unknown mode should fall back to disabled");
		check(config.servers().equals(List.of("a.example.com")), "entries should be trimmed and blanks dropped");
		check(read(path).contains("\"resetOnWorldExit\""), "missing settings should be written to the file");

		write(path, "not json {");
		AirJumpConfig broken = AirJumpConfig.load(path);
		check(!broken.isEnabled(), "an unreadable file should fall back to the defaults");
		check(read(path).equals("not json {"), "an unreadable file should be left untouched");
	}

	private static void checkMultiplayerRules(final Path directory) {
		AirJumpConfig config = AirJumpConfig.load(directory.resolve("rules.json"));
		config.setEnabled(true);
		AirJumpController controller = customController(config);

		check(!controller.isActive(), "nothing should be active outside a world");
		controller.onJoin(Scene.SINGLEPLAYER);
		check(controller.isActive(), "singleplayer should always be allowed");

		controller.onJoin(SERVER_A);
		check(!controller.isAllowed(), "the disabled mode should rule out every server");
		check(controller.toggle() == AirJumpController.ToggleResult.BLOCKED, "toggling should be blocked");
		check(config.isEnabled(), "a blocked toggle should leave the state unchanged");

		config.setServers(List.of("a.example.com"));
		config.setMultiplayerMode(MultiplayerMode.WHITELIST);
		check(controller.isActive(), "a whitelisted server should be allowed");
		check(controller.toggle() == AirJumpController.ToggleResult.OFF, "toggling should work when allowed");
		check(controller.toggle() == AirJumpController.ToggleResult.ON, "toggling should work when allowed");
		controller.onJoin(SERVER_B);
		check(!controller.isAllowed(), "a server missing from the whitelist should be ruled out");
		controller.onJoin(UNKNOWN_SERVER);
		check(!controller.isAllowed(), "an unknown address should not count as whitelisted");

		config.setMultiplayerMode(MultiplayerMode.BLACKLIST);
		check(controller.isAllowed(), "an unknown address should not count as blacklisted");
		controller.onJoin(SERVER_B);
		check(controller.isAllowed(), "a server missing from the blacklist should be allowed");
		controller.onJoin(SERVER_A);
		check(!controller.isAllowed(), "a blacklisted server should be ruled out");

		controller.onDisconnect();
		check(!controller.isActive(), "nothing should be active after disconnecting");
	}

	private static void checkResetRules(final Path directory) {
		AirJumpConfig config = AirJumpConfig.load(directory.resolve("reset.json"));
		config.setResetOnGameExit(true);
		config.setSingleplayerDefault(true);
		config.setEnabled(false);

		// A fresh controller stands for a game that has just started.
		AirJumpController controller = customController(config);
		controller.onJoin(SERVER_A);
		check(!config.isEnabled(), "a ruled-out server should not apply the game exit reset");
		controller.onDisconnect();
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.isEnabled(), "the first allowed world after starting should restore the default");
		controller.onDisconnect();
		config.setEnabled(false);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(!config.isEnabled(), "later worlds should keep the state without reset on world exit");
		controller.onDisconnect();

		config.setResetOnWorldExit(true);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.isEnabled(), "reset on world exit should restore the singleplayer default");
		controller.onDisconnect();

		config.setMultiplayerMode(MultiplayerMode.WHITELIST);
		config.setServers(List.of("a.example.com"));
		config.setMultiplayerDefault(false);
		controller.onJoin(SERVER_A);
		check(!config.isEnabled(), "an allowed server should restore the server default");
		controller.onDisconnect();
	}

	/**
	 * Checks the configuration modes: until the player chooses one, OneConfig mode while OneConfig is installed and
	 * custom mode otherwise; OneConfig mode only while OneConfig is installed; and disabled mode turning air jumps off
	 * and ignoring the toggle key and reset rules.
	 */
	private static void checkModes(final Path directory) {
		ConfigMode unchosen = OneConfigBridge.isAvailable() ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM;
		Path path = directory.resolve("modes.json");
		AirJumpConfig config = AirJumpConfig.load(path);
		check(config.storedMode() == null, "no mode should be chosen by default");
		check(!read(path).contains("\"mode\""), "a mode that was not chosen should be left out of the file");
		check(config.effectiveMode() == unchosen, "without a choice, the mode should be " + unchosen + ", was "
				+ config.effectiveMode());

		Path older = directory.resolve("modes-1.1.0.json");
		write(older, "{\"enabled\": true}");
		AirJumpConfig upgraded = AirJumpConfig.load(older);
		check(upgraded.storedMode() == null && upgraded.isEnabled(),
				"a 1.1.0 file should load without a chosen mode and keep its settings");

		config.setMode(ConfigMode.CUSTOM);
		check(read(path).contains("\"mode\": \"custom\""), "a chosen mode should be saved");
		check(config.effectiveMode() == ConfigMode.CUSTOM, "a chosen custom mode should apply");

		config.setMode(ConfigMode.ONECONFIG);
		AirJumpConfig reloaded = AirJumpConfig.load(path);
		check(reloaded.storedMode() == ConfigMode.ONECONFIG, "OneConfig mode should be saved");
		check(reloaded.effectiveMode() == unchosen, "OneConfig mode should apply only while OneConfig is installed, "
				+ "expected " + unchosen + ", was " + reloaded.effectiveMode());

		config.setEnabled(true);
		config.setResetOnWorldExit(true);
		config.setMode(ConfigMode.DISABLED);
		AirJumpController controller = new AirJumpController(config::effective, config::editable);
		controller.onJoin(Scene.SINGLEPLAYER);
		check(config.isEnabled(), "disabled mode should not apply the reset rules");
		check(!controller.isActive(), "disabled mode should keep air jumps off");
		check(AirJumpValues.copyOf(config.effective()).equals(AirJumpValues.DISABLED),
				"disabled mode should apply the disabled values");
		check(config.editable().isEmpty(), "disabled mode should offer nothing to edit");
		check(controller.toggle() == AirJumpController.ToggleResult.UNAVAILABLE,
				"toggling should be unavailable in disabled mode");
		check(config.isEnabled(), "toggling in disabled mode should change nothing");

		config.setMode(ConfigMode.CUSTOM);
		check(controller.isActive(), "custom mode should apply the custom settings again");
	}

	/**
	 * Settings without scene rules, as OneConfig's are, start with air jumps off. Once they are on, every scene allows
	 * them, and joining a world resets nothing.
	 */
	private static void checkWithoutSceneRules() {
		check(AirJumpValues.ONECONFIG_DEFAULTS.sceneRules() == null, "OneConfig's settings should have no scene rules");
		SettingsWithoutSceneRules settings = new SettingsWithoutSceneRules();
		check(!settings.isEnabled(), "OneConfig's toggle should be off by default");
		AirJumpController controller = new AirJumpController(() -> settings, () -> Optional.of(settings));
		controller.onJoin(SERVER_A);
		check(controller.isAllowed() && !controller.isActive(),
				"without scene rules, a server should be allowed while air jumps stay off");
		check(controller.toggle() == AirJumpController.ToggleResult.ON,
				"the toggle should work on any server without scene rules");
		controller.onDisconnect();

		for (Scene scene : List.of(Scene.SINGLEPLAYER, SERVER_A, SERVER_B, UNKNOWN_SERVER)) {
			controller.onJoin(scene);
			check(controller.isActive(), "without scene rules, air jumps should be active in " + scene);
			check(settings.isEnabled(), "without scene rules, joining " + scene + " should reset nothing");
			controller.onDisconnect();
		}
	}

	/** A controller that reads the custom settings of {@code config}, whatever its mode. */
	private static AirJumpController customController(final AirJumpConfig config) {
		return new AirJumpController(() -> config, () -> Optional.of(config));
	}

	/** Editable settings without scene rules, standing in for OneConfig's, which only exist while it is installed. */
	private static final class SettingsWithoutSceneRules implements EditableSettings {
		private boolean enabled = AirJumpValues.ONECONFIG_DEFAULTS.isEnabled();

		@Override
		public boolean isEnabled() {
			return this.enabled;
		}

		@Override
		public void setEnabled(final boolean enabled) {
			this.enabled = enabled;
		}

		@Override
		public @Nullable SceneRules sceneRules() {
			return null;
		}
	}

	private static Path createTempDirectory() {
		try {
			return Files.createTempDirectory("airjump-gametest");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void write(final Path path, final String content) {
		try {
			Files.writeString(path, content);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(final Path path) {
		try {
			return Files.readString(path);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
