package com.urntt.airjump.gametest;

import static com.urntt.airjump.gametest.GameTestSupport.LOGGER;
import static com.urntt.airjump.gametest.GameTestSupport.check;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.urntt.airjump.AirJumpClient;
import com.urntt.airjump.compat.OneConfigBridge;
import com.urntt.airjump.config.AirJumpConfig;
import com.urntt.airjump.config.AirJumpConfigScreen;
import com.urntt.airjump.config.AirJumpValues;
import com.urntt.airjump.config.ConfigMode;
import com.urntt.airjump.config.MultiplayerMode;
import com.urntt.airjump.config.SceneRules;
import com.urntt.airjump.config.ServerListScreen;
import com.urntt.airjump.config.SettingKeys;
import com.urntt.airjump.gametest.mixin.AbstractWidgetAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;

/**
 * Checks the configuration modes and the settings screen. The test client runs without OneConfig by default and with
 * it when Gradle is given {@code -PoneConfigRuntime=true}; the checks follow whichever modes are offered. It runs
 * before the tests that join a world, because the run directory starts empty, so no mode has been chosen yet. It
 * leaves custom mode selected.
 */
@SuppressWarnings("UnstableApiUsage")
public final class AirJumpConfigScreenGameTest implements FabricClientGameTest {
	/** The main toggle. */
	private static final int BEHAVIOR_WIDGETS = 1;
	/** Four toggles for the defaults and reset rules, the multiplayer mode, and the server list button. */
	private static final int SCENE_RULE_WIDGETS = 4 + 2;
	/** How long a hovered widget may take to show its tooltip. */
	private static final int TOOLTIP_TICKS = 20;

	@Override
	public void runTest(final ClientGameTestContext context) {
		AirJumpConfig config = AirJumpClient.config();
		boolean oneConfigInstalled = FabricLoader.getInstance().isModLoaded(OneConfigBridge.MOD_ID);
		check(OneConfigBridge.isAvailable() == oneConfigInstalled,
				"OneConfig mode should be available exactly when OneConfig is installed (installed: " + oneConfigInstalled + ")");

		ConfigMode unchosen = oneConfigInstalled ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM;
		check(config.storedMode() == null, "no mode should be chosen yet, was " + config.storedMode());
		check(config.effectiveMode() == unchosen, "without a choice, the mode should be " + unchosen + ", was "
				+ config.effectiveMode());
		AirJumpValues applied = context.computeOnClient(client -> AirJumpValues.copyOf(config.effective()));
		AirJumpValues expectedDefaults = oneConfigInstalled ? AirJumpValues.ONECONFIG_DEFAULTS : AirJumpValues.DEFAULTS;
		check(applied.equals(expectedDefaults), "without a choice, " + unchosen + " mode's defaults should apply, was "
				+ applied);

		context.setScreen(() -> new AirJumpConfigScreen(null));
		parkCursor(context);
		context.takeScreenshot("airjump-config-default");
		checkSettingWidgets(context, unchosen);

		checkModeCycle(context, config, oneConfigInstalled ? List.of(ConfigMode.values())
				: List.of(ConfigMode.DISABLED, ConfigMode.CUSTOM), unchosen);
		context.runOnClient(client -> config.setMode(ConfigMode.CUSTOM));

		context.runOnClient(client -> {
			config.setMultiplayerMode(MultiplayerMode.WHITELIST);
			config.setServers(List.of("mc.example.com", "192.168.1.5"));
		});
		for (String language : List.of("en_us", "zh_cn")) {
			setLanguage(context, language);
			checkTooltips(context, config, language);
			screenshotAllOptions(context, language);
		}
		setLanguage(context, "en_us");
		context.runOnClient(client -> {
			config.setMultiplayerMode(SceneRules.DEFAULTS.multiplayerMode());
			config.setServers(SceneRules.DEFAULTS.servers());
		});
		context.setScreen(() -> null);
	}

	/**
	 * Clicks the mode button through every offered mode, in the button's order, and back to {@code start}. OneConfig
	 * mode is only offered while OneConfig is installed.
	 */
	private static void checkModeCycle(final ClientGameTestContext context, final AirJumpConfig config,
			final List<ConfigMode> modes, final ConfigMode start) {
		// A custom value that differs from OneConfig's default shows which settings apply in OneConfig mode.
		boolean markerDefault = AirJumpValues.ONECONFIG_DEFAULTS.isEnabled();
		context.runOnClient(client -> config.setEnabled(!markerDefault));

		int first = modes.indexOf(start);
		for (int i = 1; i <= modes.size(); i++) {
			ConfigMode expected = modes.get((first + i) % modes.size());
			clickWidget(context, widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() instanceof ConfigMode);
			context.waitForScreen(AirJumpConfigScreen.class);
			check(config.storedMode() == expected, "the mode button should switch to " + expected + ", was " + config.storedMode());
			check(AirJumpConfig.load(AirJumpConfig.defaultPath()).storedMode() == expected, "the " + expected + " mode should be saved");
			checkSettingWidgets(context, expected);
			parkCursor(context);
			context.takeScreenshot("airjump-config-" + expected.name().toLowerCase(Locale.ROOT));

			AirJumpValues applied = context.computeOnClient(client -> AirJumpValues.copyOf(config.effective()));
			switch (expected) {
				case DISABLED -> check(applied.equals(AirJumpValues.DISABLED), "disabled mode should apply the disabled values");
				case ONECONFIG -> {
					check(applied.isEnabled() == markerDefault && applied.sceneRules() == null,
							"OneConfig mode should apply OneConfig's settings, which have no scene rules, was " + applied);
					checkOneConfigPage(context);
				}
				case CUSTOM -> check(applied.isEnabled() != markerDefault, "custom mode should apply the custom settings");
			}
		}

		context.runOnClient(client -> config.setEnabled(AirJumpValues.DEFAULTS.isEnabled()));
	}

	/** In OneConfig mode, the screen links to the mod's OneConfig page. */
	private static void checkOneConfigPage(final ClientGameTestContext context) {
		clickWidget(context, widget -> widget instanceof Button && hasKey(widget, SettingKeys.OPEN_ONECONFIG));
		context.waitFor(client -> client.gui.screen() != null && !(client.gui.screen() instanceof AirJumpConfigScreen));
		context.waitTicks(20);
		context.takeScreenshot("airjump-oneconfig-page");
		String screen = context.computeOnClient(client -> client.gui.screen().getClass().getName());
		LOGGER.info("Open in OneConfig shows {}", screen);
		context.setScreen(() -> new AirJumpConfigScreen(null));
		// The option list positions its widgets while rendering, so let it render before clicking.
		context.waitTicks(2);
	}

	/**
	 * Hovers every widget that has a tooltip, in every mode the screen can show, and checks that vanilla draws the
	 * whole tooltip inside the window. The tests run in an 854 x 480 window, the smallest the game allows, where the
	 * tall tooltip of a widget near the top, which vanilla then places above the widget, could run off the screen.
	 * Without OneConfig, a stored OneConfig mode shows the note that OneConfig is missing instead. Leaves custom mode
	 * selected.
	 */
	private static void checkTooltips(final ClientGameTestContext context, final AirJumpConfig config,
			final String language) {
		for (ConfigMode mode : ConfigMode.values()) {
			context.runOnClient(client -> config.setMode(mode));
			String shown = mode == ConfigMode.ONECONFIG && !OneConfigBridge.isAvailable()
					? "oneconfig-missing"
					: mode.name().toLowerCase(Locale.ROOT);
			context.setScreen(() -> new AirJumpConfigScreen(null));
			// The option list positions its widgets while rendering, so let it render first.
			context.waitTicks(2);
			int count = context.computeOnClient(client -> tooltipWidgets(client).size());
			check(count > 0, "the settings screen should have widgets with tooltips in " + shown + " mode");
			for (int index = 0; index < count; index++) {
				checkTooltip(context, index, language + "-" + shown);
			}
		}
		context.runOnClient(client -> config.setMode(ConfigMode.CUSTOM));
		parkCursor(context);
	}

	/**
	 * Hovers the widget with the real mouse and checks the tooltip that {@code GuiGraphicsExtractorMixin} records: it
	 * must have as many lines as the widget's own tooltip, so that it is not another widget's, and lie inside the
	 * screen. Keeps a screenshot of the longest tooltips, those of the mode and the multiplayer mode.
	 */
	private static void checkTooltip(final ClientGameTestContext context, final int index, final String label) {
		// A list only positions the widgets of the rows it shows, so scroll the widget's row into view first.
		context.runOnClient(client -> scrollIntoView(client, tooltipWidgets(client).get(index)));
		context.waitTicks(2);
		double[] center = context.computeOnClient(client -> windowCenter(client, tooltipWidgets(client).get(index)));
		context.getInput().setCursorPos(center[0], center[1]);
		context.waitTick();
		TooltipRecorder.clear();
		TooltipRecorder.Frame frame = null;
		for (int tick = 0; frame == null && tick < TOOLTIP_TICKS; tick++) {
			context.waitTick();
			frame = TooltipRecorder.last();
		}
		String widget = context.computeOnClient(client -> tooltipWidgets(client).get(index).getMessage().getString());
		check(frame != null, "hovering \"" + widget + "\" (" + label + ") should show its tooltip");
		int lines = context.computeOnClient(client -> tooltip(tooltipWidgets(client).get(index)).toCharSequence(client).size());
		check(frame.lines() == lines, "the tooltip drawn while hovering \"" + widget + "\" (" + label + ") has "
				+ frame.lines() + " lines, but the widget's own tooltip has " + lines);
		LOGGER.info("Tooltip of \"{}\" ({}): {} lines at ({}, {})-({}, {}) on a {} x {} screen", widget, label,
				frame.lines(), frame.left(), frame.top(), frame.right(), frame.bottom(), frame.screenWidth(),
				frame.screenHeight());
		check(frame.fitsOnScreen(), "the tooltip of \"" + widget + "\" (" + label + ") runs off the screen: " + frame);

		boolean longTooltip = context.computeOnClient(client -> tooltipWidgets(client).get(index) instanceof CycleButton<?> cycle
				&& (cycle.getValue() instanceof ConfigMode || cycle.getValue() instanceof MultiplayerMode));
		if (longTooltip) {
			String name = context.computeOnClient(client -> tooltipWidgets(client).get(index) instanceof CycleButton<?> cycle
					&& cycle.getValue() instanceof ConfigMode ? "mode" : "multiplayer-mode");
			context.takeScreenshot("airjump-tooltip-" + label + "-" + name);
		}
	}

	/** The widgets of the open screen that have a tooltip, in a stable order. */
	private static List<AbstractWidget> tooltipWidgets(final Minecraft client) {
		return widgets(client).stream().filter(widget -> tooltip(widget) != null).toList();
	}

	private static @Nullable Tooltip tooltip(final AbstractWidget widget) {
		return ((AbstractWidgetAccessor) widget).airjump$tooltip().get();
	}

	/** Scrolls the option list so that the row holding the widget is fully in view. */
	private static void scrollIntoView(final Minecraft client, final AbstractWidget widget) {
		for (AbstractWidget candidate : widgets(client)) {
			if (!(candidate instanceof ContainerObjectSelectionList<?> list)) {
				continue;
			}
			for (Object child : list.children()) {
				if (child instanceof ContainerObjectSelectionList.Entry<?> row && row.children().contains(widget)) {
					int top = row.getY();
					int bottom = top + row.getHeight();
					if (top < list.getY()) {
						list.setScrollAmount(list.scrollAmount() - (list.getY() - top));
					} else if (bottom > list.getBottom()) {
						list.setScrollAmount(list.scrollAmount() + (bottom - list.getBottom()));
					}
				}
			}
		}
	}

	/** The center of the widget, in the window coordinates the test input uses. */
	private static double[] windowCenter(final Minecraft client, final AbstractWidget widget) {
		Window window = client.getWindow();
		double scale = window.getScreenWidth() / (double) window.getGuiScaledWidth();
		return new double[] {(widget.getX() + widget.getWidth() / 2.0) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale};
	}

	/** Shows the whole screen from top to bottom, then the server list screen. */
	private static void screenshotAllOptions(final ClientGameTestContext context, final String language) {
		context.setScreen(() -> new AirJumpConfigScreen(null));
		parkCursor(context);
		context.takeScreenshot("airjump-config-" + language + "-top");
		double[] center = screenCenter(context);
		context.getInput().setCursorPos(center[0], center[1]);
		context.getInput().scroll(-100);
		parkCursor(context);
		context.takeScreenshot("airjump-config-" + language + "-bottom");

		context.setScreen(() -> new ServerListScreen(new AirJumpConfigScreen(null), AirJumpClient.config()));
		parkCursor(context);
		context.takeScreenshot("airjump-server-list-" + language);
	}

	/** The center of the window, in the cursor coordinates the test input uses. */
	private static double[] screenCenter(final ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			Window window = client.getWindow();
			return new double[] {window.getScreenWidth() / 2.0, window.getScreenHeight() / 2.0};
		});
	}

	private static void setLanguage(final ClientGameTestContext context, final String code) {
		CompletableFuture<Void> reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(code);
			client.options.languageCode = code;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone() && client.gui.overlay() == null);
	}

	/** Clicks the first widget of the open screen that matches, with the real mouse. */
	private static void clickWidget(final ClientGameTestContext context, final Predicate<AbstractWidget> matches) {
		double[] position = context.computeOnClient(client -> {
			AbstractWidget widget = widgets(client).stream()
					.filter(matches)
					.findFirst()
					.orElseThrow(() -> new AssertionError("widget to click not found"));
			return windowCenter(client, widget);
		});
		context.getInput().setCursorPos(position[0], position[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	/** Moves the cursor into a corner, so that no tooltip covers the screenshot. */
	private static void parkCursor(final ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(2);
	}

	/**
	 * Checks that every widget that edits a setting is there, and that they can only be edited in custom mode.
	 * OneConfig mode has no defaults, reset rules, or multiplayer rules, so their widgets are left out there.
	 */
	private static void checkSettingWidgets(final ClientGameTestContext context, final ConfigMode mode) {
		int expected = BEHAVIOR_WIDGETS + (mode == ConfigMode.ONECONFIG ? 0 : SCENE_RULE_WIDGETS);
		boolean editable = mode == ConfigMode.CUSTOM;
		context.runOnClient(client -> {
			List<AbstractWidget> settings = widgets(client).stream()
					.filter(widget -> widget instanceof CycleButton<?> cycle
							&& (cycle.getValue() instanceof Boolean || cycle.getValue() instanceof MultiplayerMode)
							|| widget instanceof Button && hasKey(widget, SettingKeys.EDIT_SERVERS))
					.toList();
			check(settings.size() == expected, "expected " + expected + " setting widgets in " + mode + " mode, found "
					+ settings.size() + ": " + widgets(client).stream()
							.map(widget -> widget.getClass().getSimpleName() + "[" + widget.getMessage().getString() + "]")
							.toList());
			check(settings.stream().allMatch(widget -> widget.active == editable), "settings should "
					+ (editable ? "be editable" : "be greyed out") + " in " + mode + " mode");
		});
	}

	/** Whether the widget's message is the translation of {@code key}. */
	private static boolean hasKey(final AbstractWidget widget, final String key) {
		return widget.getMessage().getContents() instanceof TranslatableContents contents && contents.getKey().equals(key);
	}

	private static List<AbstractWidget> widgets(final Minecraft client) {
		Screen screen = Objects.requireNonNull(client.gui.screen(), "no screen is open");
		List<AbstractWidget> widgets = new ArrayList<>();
		collect(screen.children(), widgets);
		return widgets;
	}

	private static void collect(final List<? extends GuiEventListener> listeners, final List<AbstractWidget> widgets) {
		for (GuiEventListener listener : listeners) {
			if (listener instanceof AbstractWidget widget) {
				widgets.add(widget);
			}
			if (listener instanceof ContainerEventHandler container) {
				collect(container.children(), widgets);
			}
		}
	}
}
