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
	/** Smallest value of each colour channel of a white pixel. */
	private static final int WHITE_MIN = 250;
	/**
	 * A pixel belongs to the mod's icon on its OneConfig card when every pixel within this distance is white too. The
	 * icon is a white square, while the letters on it and the text around it are thinner than that.
	 */
	private static final int ICON_CORE_RADIUS = 2;
	/** Largest difference between the width and the height of the icon found, in pixels. */
	private static final int ICON_SQUARENESS_TOLERANCE = 2;
	/** First and last row of the card's name bar sampled, in icon sizes below the icon. */
	private static final double NAME_BAR_TOP = 0.7;
	private static final double NAME_BAR_BOTTOM = 1.1;
	/**
	 * Distance of the columns of the card's name bar sampled from the icon's center, in icon sizes, on both sides.
	 * The mod's name in the middle of the bar lies between them.
	 */
	private static final double NAME_BAR_INNER = 0.8;
	private static final double NAME_BAR_OUTER = 1.8;
	/**
	 * The name bar counts as blue when its blue channel exceeds its red one by more than this. OneConfig 1.10 draws
	 * it at about (50, 81, 255) while the mod is enabled and at about (51, 57, 68) otherwise.
	 */
	private static final int BLUE_MARGIN = 100;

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
		checkOneConfigCard(context, true);
		context.getInput().pressKey(toggleKey);
		context.waitTick();
		check(!oneConfigEnabled(context), "in OneConfig mode the toggle key should turn OneConfig's toggle off again");
		checkOneConfigCard(context, false);
		configure(context, config -> config.setMode(ConfigMode.CUSTOM));
	}

	private static boolean oneConfigEnabled(final ClientGameTestContext context) {
		return context.computeOnClient(client -> OneConfigBridge.settings().orElseThrow().isEnabled());
	}

	/**
	 * Checks that OneConfig shows and saves the state the toggle key set: the name bar of the mod's card in its mod
	 * list is blue exactly while air jumps are enabled, and OneConfig's file holds the same state.
	 *
	 * <p>The card is found and its colour read from a screenshot, so the check depends on how OneConfig draws its mod
	 * list. If it fails after a OneConfig update, look at the screenshot to tell a changed look from a card that no
	 * longer follows the toggle.
	 */
	private static void checkOneConfigCard(final ClientGameTestContext context, final boolean enabled) {
		String state = enabled ? "on" : "off";
		context.runOnClient(client -> OneConfigBridge.openOneConfig());
		context.waitFor(client -> client.gui.screen() != null);
		// Keep the cursor off the card, so that no hover effect changes its colours.
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(ONECONFIG_OPEN_TICKS);
		Path screenshot = context.takeScreenshot("airjump-oneconfig-card-" + state);
		context.setScreen(() -> null);

		int[] color = nameBarColor(screenshot);
		LOGGER.info("Name bar of the OneConfig card with the toggle {}: rgb({}, {}, {})", state, color[0], color[1], color[2]);
		boolean blue = color[2] - color[0] > BLUE_MARGIN;
		check(blue == enabled, "the name bar of the OneConfig card should be " + (enabled ? "blue" : "grey")
				+ " with the toggle " + state + ", was rgb(" + color[0] + ", " + color[1] + ", " + color[2] + "); see "
				+ screenshot.getFileName());

		Path file = FabricLoader.getInstance().getConfigDir().resolve(OneConfigBridge.CONFIG_FILE_NAME);
		Boolean saved = savedOneConfigState(file);
		for (int tick = 0; !Boolean.valueOf(enabled).equals(saved) && tick < ONECONFIG_SAVE_TICKS; tick++) {
			context.waitTick();
			saved = savedOneConfigState(file);
		}
		check(Boolean.valueOf(enabled).equals(saved), "OneConfig should save the toggle " + state + " to "
				+ file.getFileName() + ", but it holds " + saved);
	}

	/**
	 * Finds the mod's icon on its OneConfig card in a screenshot of the mod list, and returns the average colour of
	 * the card's name bar below it, leaving out the mod's name.
	 */
	private static int[] nameBarColor(final Path screenshot) {
		BufferedImage image;
		try {
			image = ImageIO.read(screenshot.toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		int width = image.getWidth();
		int height = image.getHeight();
		boolean[][] white = new boolean[height][width];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int rgb = image.getRGB(x, y);
				white[y][x] = (rgb >> 16 & 0xFF) >= WHITE_MIN && (rgb >> 8 & 0xFF) >= WHITE_MIN && (rgb & 0xFF) >= WHITE_MIN;
			}
		}

		int minX = width;
		int minY = height;
		int maxX = -1;
		int maxY = -1;
		for (int y = ICON_CORE_RADIUS; y < height - ICON_CORE_RADIUS; y++) {
			for (int x = ICON_CORE_RADIUS; x < width - ICON_CORE_RADIUS; x++) {
				if (isIconCore(white, x, y)) {
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		check(maxX >= 0, "the mod's icon was not found on OneConfig's mod list; see " + screenshot.getFileName());
		int iconWidth = maxX - minX + 1 + 2 * ICON_CORE_RADIUS;
		int iconSize = maxY - minY + 1 + 2 * ICON_CORE_RADIUS;
		check(Math.abs(iconWidth - iconSize) <= ICON_SQUARENESS_TOLERANCE, "the white area found on OneConfig's mod list, "
				+ iconWidth + "x" + iconSize + " pixels at (" + minX + ", " + minY + "), is not the mod's square icon; see "
				+ screenshot.getFileName());

		int centerX = (minX + maxX) / 2;
		int bottom = maxY + ICON_CORE_RADIUS;
		long[] sum = new long[3];
		int count = 0;
		for (int y = bottom + (int) Math.round(NAME_BAR_TOP * iconSize); y <= bottom + Math.round(NAME_BAR_BOTTOM * iconSize); y++) {
			for (int offset = (int) Math.round(NAME_BAR_INNER * iconSize); offset <= Math.round(NAME_BAR_OUTER * iconSize); offset++) {
				for (int x : new int[] {centerX - offset, centerX + offset}) {
					int rgb = image.getRGB(x, y);
					sum[0] += rgb >> 16 & 0xFF;
					sum[1] += rgb >> 8 & 0xFF;
					sum[2] += rgb & 0xFF;
					count++;
				}
			}
		}
		return new int[] {(int) (sum[0] / count), (int) (sum[1] / count), (int) (sum[2] / count)};
	}

	private static boolean isIconCore(final boolean[][] white, final int x, final int y) {
		for (int dy = -ICON_CORE_RADIUS; dy <= ICON_CORE_RADIUS; dy++) {
			for (int dx = -ICON_CORE_RADIUS; dx <= ICON_CORE_RADIUS; dx++) {
				if (!white[y + dy][x + dx]) {
					return false;
				}
			}
		}
		return true;
	}

	/** The state saved in OneConfig's file, or {@code null} while the file cannot be read. */
	private static @Nullable Boolean savedOneConfigState(final Path file) {
		try (Reader reader = Files.newBufferedReader(file)) {
			return JsonParser.parseReader(reader).getAsJsonObject().get(OneConfigBridge.ENABLED_PROPERTY).getAsBoolean();
		} catch (IOException | RuntimeException e) {
			return null;
		}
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
