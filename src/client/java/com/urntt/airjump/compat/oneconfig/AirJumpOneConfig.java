package com.urntt.airjump.compat.oneconfig;

import com.urntt.airjump.AirJumpClient;
import com.urntt.airjump.config.AirJumpValues;
import com.urntt.airjump.config.EditableSettings;
import com.urntt.airjump.config.SceneRules;
import org.jspecify.annotations.Nullable;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;

/**
 * The settings OneConfig manages in OneConfig mode: the main toggle, off by default, which OneConfig offers in the
 * menu of the mod's card in its mod list. There are no defaults, reset rules, or multiplayer rules; OneConfig's
 * profiles take their place, so once the toggle is on, air jumps apply in singleplayer and on every server.
 */
public final class AirJumpOneConfig extends Config implements EditableSettings {
	/**
	 * OneConfig keeps its files in the same config directory as the mod's own {@code airjump.json} and watches them
	 * for changes, so its file needs a name of its own.
	 */
	private static final String FILE_NAME = AirJumpClient.MOD_ID + "-oneconfig.json";

	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + AirJumpClient.MOD_ID + "/icon.png";

	/** The main toggle, which OneConfig offers as "Enable" and "Disable" in the menu of the mod's card. */
	@MasterToggle
	public boolean enabled = AirJumpValues.ONECONFIG_DEFAULTS.isEnabled();

	public AirJumpOneConfig() {
		super(FILE_NAME, ICON_PATH, AirJumpClient.MOD_ID, Category.UTILITY);
	}

	@Override
	public boolean isEnabled() {
		return this.enabled;
	}

	@Override
	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
		this.save();
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public @Nullable SceneRules sceneRules() {
		return AirJumpValues.ONECONFIG_DEFAULTS.sceneRules();
	}
}
