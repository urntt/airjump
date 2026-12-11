package com.urntt.airjump.compat.oneconfig;

import com.urntt.airjump.AirJumpClient;
import com.urntt.airjump.compat.OneConfigBridge;
import com.urntt.airjump.config.AirJumpValues;
import com.urntt.airjump.config.EditableSettings;
import com.urntt.airjump.config.SceneRules;
import org.jspecify.annotations.Nullable;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;

/**
 * The settings OneConfig manages in OneConfig mode: the main toggle, off by default. In OneConfig's mod list, the name
 * bar at the bottom of the mod's card switches it and is blue while it is on; the card's right-click menu offers
 * "Enable" and "Disable" too. There are no defaults, reset rules, or multiplayer rules; OneConfig's profiles take
 * their place, so once the toggle is on, air jumps apply in singleplayer and on every server.
 */
public final class AirJumpOneConfig extends Config implements EditableSettings {
	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + AirJumpClient.MOD_ID + "/icon.png";

	/**
	 * The main toggle, shown as the name bar of the mod's card. OneConfig names its property after it, so its name is
	 * {@link OneConfigBridge#ENABLED_PROPERTY}.
	 */
	@MasterToggle
	public boolean enabled = AirJumpValues.ONECONFIG_DEFAULTS.isEnabled();

	public AirJumpOneConfig() {
		super(OneConfigBridge.CONFIG_FILE_NAME, ICON_PATH, AirJumpClient.MOD_ID, Category.UTILITY);
	}

	@Override
	public boolean isEnabled() {
		return this.enabled;
	}

	/**
	 * Sets the toggle through its property rather than the field, because OneConfig's card and menus only follow
	 * changes made through the property, and saves it: the property does not write OneConfig's file until OneConfig
	 * next saves for another reason, such as its screen closing.
	 */
	@Override
	public void setEnabled(final boolean enabled) {
		this.getTree().getProp(OneConfigBridge.ENABLED_PROPERTY).setAs(enabled);
		this.save();
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public @Nullable SceneRules sceneRules() {
		return AirJumpValues.ONECONFIG_DEFAULTS.sceneRules();
	}
}
