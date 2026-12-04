package com.urntt.airjump.config;

/**
 * Settings that the toggle key binding and the reset rules can change: the mod's own settings and the ones registered
 * with OneConfig.
 */
public interface EditableSettings extends AirJumpSettings {
	/** Changes and saves the main toggle. */
	void setEnabled(boolean enabled);
}
