package com.urntt.airjump.config;

import org.jspecify.annotations.Nullable;

/**
 * An immutable set of settings.
 *
 * @param enabled    the main toggle
 * @param sceneRules where air jumps may be active and what a reset restores, or {@code null} for everywhere and nothing
 */
public record AirJumpValues(boolean enabled, @Nullable SceneRules sceneRules) implements AirJumpSettings {
	/** The defaults of the mod's own settings: air jumps are off, and every server is ruled out. */
	public static final AirJumpValues DEFAULTS = new AirJumpValues(false, SceneRules.DEFAULTS);

	/**
	 * The defaults of the OneConfig settings: air jumps are off until the player turns them on with the toggle on the
	 * mod's OneConfig card, and then apply in singleplayer and on every server.
	 */
	public static final AirJumpValues ONECONFIG_DEFAULTS = new AirJumpValues(false, null);

	/** Applied in disabled mode: air jumps are off, and nothing would turn them on. */
	public static final AirJumpValues DISABLED = new AirJumpValues(false, SceneRules.DEFAULTS);

	@Override
	public boolean isEnabled() {
		return this.enabled;
	}

	/** Copies the current values of {@code settings}. */
	public static AirJumpValues copyOf(final AirJumpSettings settings) {
		return new AirJumpValues(settings.isEnabled(), settings.sceneRules());
	}
}
