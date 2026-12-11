package com.urntt.airjump.gametest;

import static com.urntt.airjump.gametest.GameTestSupport.LOGGER;
import static com.urntt.airjump.gametest.GameTestSupport.bindKey;
import static com.urntt.airjump.gametest.GameTestSupport.check;
import static com.urntt.airjump.gametest.GameTestSupport.checkJumps;
import static com.urntt.airjump.gametest.GameTestSupport.configure;
import static com.urntt.airjump.gametest.GameTestSupport.holdJump;
import static com.urntt.airjump.gametest.GameTestSupport.isEnabled;
import static com.urntt.airjump.gametest.GameTestSupport.jump;
import static com.urntt.airjump.gametest.GameTestSupport.loadSavedConfig;
import static com.urntt.airjump.gametest.GameTestSupport.modifierKey;
import static com.urntt.airjump.gametest.GameTestSupport.prepareWorld;
import static com.urntt.airjump.gametest.GameTestSupport.unbindKey;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.airjump.AirJumpClient;
import com.urntt.airjump.compat.OneConfigBridge;
import com.urntt.airjump.config.AirJumpConfigScreen;
import com.urntt.airjump.config.AirJumpValues;
import com.urntt.airjump.config.ConfigMode;
import com.urntt.airjump.config.SceneRules;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.jspecify.annotations.Nullable;

/**
 * Checks air jumps, the toggle key in each configuration mode, the settings key, and the reset on world exit in
 * singleplayer worlds.
 */
@SuppressWarnings("UnstableApiUsage")
public final class AirJumpClientGameTest implements FabricClientGameTest {
	/** Air jump presses in the sequence that checks the number of air jumps is not limited. */
	private static final int CONSECUTIVE_AIR_JUMPS = 3;
	/** Mouse button the jump key is bound to while checking air jumps from mouse button events. */
	private static final String MOUSE_JUMP_KEY = "key.mouse.4";

	/** Ticks OneConfig's mod list gets to finish its opening animation before the screenshot. */
	private static final int ONECONFIG_OPEN_TICKS = 20;
	/** Ticks OneConfig gets to save a change to its file. */
	private static final int ONECONFIG_SAVE_TICKS = 100;
	/**
	 * OneConfig draws the name bar of an enabled mod's card in its blue, about (50, 81, 255). A pixel counts as that
	 * blue when its blue channel is above the first value and exceeds its red one by more than the second.
	 */
	private static final int ONECONFIG_BLUE_MIN = 200;
	private static final int ONECONFIG_BLUE_OVER_RED_MIN = 150;
	/**
	 * OneConfig draws the name bar of a disabled mod's card in grey, about (51, 59, 71). A pixel counts as that grey
	 * when its blue and red channels differ by less than the first value and its blue channel is below the second.
	 */
	private static final int GREY_BLUE_RED_DIFFERENCE_MAX = 40;
	private static final int GREY_BLUE_MAX = 120;
	/** Smallest share of OneConfig's mod list that must turn from blue to grey. The name bar covers about 0.65% of it. */
	private static final double NAME_BAR_SHARE_MIN = 0.003;

	@Override
	public void runTest(final ClientGameTestContext context) {
		KeyMapping modifierKey = modifierKey();
		// The run directory is deleted before each run, so this is the binding of a fresh installation.
		check(modifierKey.getDefaultKey().equals(InputConstants.getKey("key.keyboard.r")), "the modifier key should default to R");
		check(context.computeOnClient(client -> modifierKey.isDefault()), "the modifier key should be bound to its default");

		configure(context, config -> {
			config.setMode(ConfigMode.CUSTOM);
			config.setSingleplayerDefault(true);
			config.setResetOnWorldExit(false);
			config.setResetOnGameExit(false);
		});
		check(!isEnabled(context), "air jumps should be off on a fresh installation");
		KeyMapping toggleKey = bindKey(context, AirJumpClient.TOGGLE_KEY_NAME, "key.keyboard.j");
		KeyMapping openSettingsKey = bindKey(context, AirJumpClient.OPEN_SETTINGS_KEY_NAME, "key.keyboard.k");

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			prepareWorld(context, singleplayer.getServer());

			double jumpHeight = jump(context, null, 0);
			LOGGER.info("Height of a single vanilla jump: {}", jumpHeight);
			check(jumpHeight > 0, "the player should leave the ground when jumping");
			checkJumps("pressing jump in mid-air with the modifier key held before turning air jumps on", jumpHeight,
					jump(context, modifierKey, 1), 1);

			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(isEnabled(context), "toggle key should turn air jumps on");
			check(loadSavedConfig().isEnabled(), "enabled state should be saved to the config file");
			checkAirJumps(context, modifierKey, jumpHeight);

			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context), "toggle key should turn air jumps off");
			check(!loadSavedConfig().isEnabled(), "disabled state should be saved to the config file");
			context.takeScreenshot("airjump-toggled-off");
			checkJumps("pressing jump in mid-air with the modifier key held while air jumps are off", jumpHeight,
					jump(context, modifierKey, 1), 1);

			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(isEnabled(context), "toggle key should turn air jumps on again");
			checkOtherModes(context, toggleKey, modifierKey, jumpHeight);

			context.getInput().pressKey(openSettingsKey);
			context.waitForScreen(AirJumpConfigScreen.class);
			context.setScreen(() -> null);

			// Leave this world disabled to check the reset on world exit below.
			configure(context, config -> config.setResetOnWorldExit(true));
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context), "toggle key should turn air jumps off before leaving");
		}

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			check(isEnabled(context), "reset on world exit should restore the singleplayer default");

			configure(context, config -> config.setResetOnWorldExit(false));
			context.getInput().pressKey(toggleKey);
			context.waitTick();
			check(!isEnabled(context), "toggle key should turn air jumps off before leaving");
		}

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			check(!isEnabled(context), "without reset on world exit the state should carry over");
		}

		configure(context, config -> {
			config.setEnabled(AirJumpValues.DEFAULTS.isEnabled());
			config.setSingleplayerDefault(SceneRules.DEFAULTS.singleplayerDefault());
		});
		unbindKey(context, toggleKey);
		unbindKey(context, openSettingsKey);
		screenshotKeyBinds(context);
	}

	/**
	 * Checks that air jumps need the modifier key, are not limited to one, are not repeated by key repeat events,
	 * and also work with the jump key bound to a mouse button.
	 */
	private static void checkAirJumps(final ClientGameTestContext context, final KeyMapping modifierKey,
			final double jumpHeight) {
		checkJumps("pressing jump in mid-air without the modifier key", jumpHeight,
				jump(context, null, 1), 1);
		checkJumps("pressing jump in mid-air with the modifier key held", jumpHeight,
				jump(context, modifierKey, 1), 2);
		checkJumps("pressing jump " + CONSECUTIVE_AIR_JUMPS + " times in mid-air with the modifier key held",
				jumpHeight, jump(context, modifierKey, CONSECUTIVE_AIR_JUMPS), CONSECUTIVE_AIR_JUMPS + 1);
		checkJumps("holding jump with the modifier key held while the key repeats", jumpHeight,
				holdJump(context, modifierKey), 1);

		KeyMapping jumpKey = context.computeOnClient(client -> client.options.keyJump);
		bindKey(context, jumpKey, MOUSE_JUMP_KEY);
		checkJumps("pressing jump bound to a mouse button in mid-air with the modifier key held", jumpHeight,
				jump(context, modifierKey, 1), 2);
		unbindKey(context, jumpKey);
	}

	/**
	 * With air jumps on in custom mode: disabled mode turns them off and makes the toggle key change nothing. In
	 * OneConfig mode, when OneConfig is installed, OneConfig's toggle applies and the toggle key changes it, leaving
	 * the custom setting alone.
	 */
	private static void checkOtherModes(final ClientGameTestContext context, final KeyMapping toggleKey,
			final KeyMapping modifierKey, final double jumpHeight) {
		configure(context, config -> config.setMode(ConfigMode.DISABLED));
		checkJumps("pressing jump in mid-air with the modifier key held in disabled mode", jumpHeight,
				jump(context, modifierKey, 1), 1);
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(isEnabled(context), "the toggle key should change nothing in disabled mode");
		context.takeScreenshot("airjump-toggle-unavailable");
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));

		if (!OneConfigBridge.isAvailable()) {
			LOGGER.info("OneConfig is not installed, so OneConfig mode is not checked in a world");
			return;
		}
		configure(context, config -> config.setMode(ConfigMode.ONECONFIG));
		check(!oneConfigEnabled(context), "OneConfig's toggle should be off by default");
		checkJumps("pressing jump in mid-air with the modifier key held in OneConfig mode with its toggle off",
				jumpHeight, jump(context, modifierKey, 1), 1);
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(oneConfigEnabled(context), "in OneConfig mode the toggle key should turn on OneConfig's toggle");
		check(isEnabled(context), "in OneConfig mode the toggle key should leave the custom setting alone");
		checkJumps("pressing jump in mid-air with the modifier key held in OneConfig mode with its toggle on",
				jumpHeight, jump(context, modifierKey, 1), 2);
		// Check the file before opening OneConfig's screen: closing it saves, which would hide a missing save.
		checkSavedOneConfigState(context, true);
		Path listOn = screenshotOneConfigList(context, "on");
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(!oneConfigEnabled(context), "in OneConfig mode the toggle key should turn OneConfig's toggle off again");
		checkSavedOneConfigState(context, false);
		Path listOff = screenshotOneConfigList(context, "off");
		checkNameBarSwitched(listOn, listOff);
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
	}

	private static boolean oneConfigEnabled(final ClientGameTestContext context) {
		return context.computeOnClient(client -> OneConfigBridge.settings().orElseThrow().isEnabled());
	}

	/** Opens OneConfig's mod list, takes a screenshot of it, and closes it again. */
	private static Path screenshotOneConfigList(final ClientGameTestContext context, final String state) {
		context.runOnClient(client -> OneConfigBridge.openOneConfig());
		context.waitFor(client -> client.gui.screen() != null);
		// Keep the cursor off the card, so that no hover effect changes its colours.
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(ONECONFIG_OPEN_TICKS);
		Path screenshot = context.takeScreenshot("airjump-oneconfig-card-" + state);
		context.setScreen(() -> null);
		return screenshot;
	}

	/** Checks that the toggle key saved its state to OneConfig's file. */
	private static void checkSavedOneConfigState(final ClientGameTestContext context, final boolean enabled) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve(OneConfigBridge.CONFIG_FILE_NAME);
		Boolean saved = savedOneConfigState(file);
		for (int tick = 0; !Boolean.valueOf(enabled).equals(saved) && tick < ONECONFIG_SAVE_TICKS; tick++) {
			context.waitTick();
			saved = savedOneConfigState(file);
		}
		check(Boolean.valueOf(enabled).equals(saved), "the toggle key should save OneConfig's toggle "
				+ (enabled ? "on" : "off") + " to " + file.getFileName() + ", but it holds " + saved);
	}

	/** The state saved in OneConfig's file, or {@code null} while the file cannot be read. */
	private static @Nullable Boolean savedOneConfigState(final Path file) {
		try (Reader reader = Files.newBufferedReader(file)) {
			return JsonParser.parseReader(reader).getAsJsonObject().get(OneConfigBridge.ENABLED_PROPERTY).getAsBoolean();
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/**
	 * Checks that the name bar of the mod's card in OneConfig's mod list followed the toggle key: it is the area that
	 * is OneConfig's blue in the screenshot taken with the toggle on and grey in the one taken with the toggle off.
	 * The rest of the list looks the same in both, including the highlighted "Mods" entry and the blue dot on the
	 * card, which stay blue.
	 *
	 * <p>The check depends on how OneConfig draws its mod list. If it fails after a OneConfig update, look at the
	 * screenshots to tell a changed look from a card that no longer follows the toggle.
	 */
	private static void checkNameBarSwitched(final Path on, final Path off) {
		BufferedImage onImage = readImage(on);
		BufferedImage offImage = readImage(off);
		int width = onImage.getWidth();
		int height = onImage.getHeight();
		check(offImage.getWidth() == width && offImage.getHeight() == height,
				"the screenshots of OneConfig's mod list should have the same size");

		int switched = 0;
		int minX = width;
		int minY = height;
		int maxX = -1;
		int maxY = -1;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				if (isOneConfigBlue(onImage.getRGB(x, y)) && isGrey(offImage.getRGB(x, y))) {
					switched++;
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}

		double share = switched / (double) (width * height);
		String found = switched + " pixels (" + String.format(Locale.ROOT, "%.2f", share * 100) + "% of the screenshot)"
				+ (switched > 0 ? " in (" + minX + ", " + minY + ")-(" + maxX + ", " + maxY + ")" : "");
		LOGGER.info("Area of OneConfig's mod list that is blue with the toggle on and grey with it off: {}", found);
		check(share >= NAME_BAR_SHARE_MIN, "the name bar of the mod's card in OneConfig's mod list should be blue with "
				+ "the toggle on and grey with it off, but only " + found + " changed that way; see " + on.getFileName()
				+ " and " + off.getFileName());
	}

	private static BufferedImage readImage(final Path path) {
		try {
			return Objects.requireNonNull(ImageIO.read(path.toFile()), "not an image: " + path);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static boolean isOneConfigBlue(final int rgb) {
		int red = rgb >> 16 & 0xFF;
		int blue = rgb & 0xFF;
		return blue > ONECONFIG_BLUE_MIN && blue - red > ONECONFIG_BLUE_OVER_RED_MIN;
	}

	private static boolean isGrey(final int rgb) {
		int red = rgb >> 16 & 0xFF;
		int blue = rgb & 0xFF;
		return Math.abs(blue - red) < GREY_BLUE_RED_DIFFERENCE_MAX && blue < GREY_BLUE_MAX;
	}

	/** Shows the mod's key binding category, which vanilla lists last, so the screenshot shows its translations. */
	private static void screenshotKeyBinds(final ClientGameTestContext context) {
		Options options = context.computeOnClient(client -> client.options);
		context.setScreen(() -> new KeyBindsScreen(null, options));
		int width = context.computeOnClient(client -> client.getWindow().getScreenWidth());
		int height = context.computeOnClient(client -> client.getWindow().getScreenHeight());
		context.getInput().setCursorPos(width / 2.0, height / 2.0);
		context.getInput().scroll(-Integer.MAX_VALUE);
		context.takeScreenshot("airjump-key-binds");
		context.setScreen(() -> null);
	}
}
