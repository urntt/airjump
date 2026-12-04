package com.urntt.airjump.config;

import org.jspecify.annotations.Nullable;

/**
 * The values the air jump reads. Implemented by the mod's own configuration, by the OneConfig integration, and by the
 * constant {@link AirJumpValues} sets.
 */
public interface AirJumpSettings {
	/** The main toggle: whether air jumps are on. */
	boolean isEnabled();

	/**
	 * Where air jumps may be active and what a reset restores, or {@code null} if they may be active everywhere and
	 * nothing is reset: OneConfig has no such rules, because its profiles take their place.
	 */
	@Nullable SceneRules sceneRules();
}
