package com.urntt.airjump;

import com.urntt.airjump.config.AirJumpSettings;
import com.urntt.airjump.config.EditableSettings;
import com.urntt.airjump.config.SceneRules;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Decides whether air jumps are available right now, from the settings of the configuration mode and the current
 * {@link Scene}. It is the only place that combines the toggle state with the scene rules (defaults, reset rules, and
 * multiplayer rules). Settings without scene rules, which OneConfig's are, allow every scene and reset nothing.
 */
public final class AirJumpController {
	/** Outcome of {@link #toggle()}. */
	public enum ToggleResult {
		/** Air jumps are now on. */
		ON,
		/** Air jumps are now off. */
		OFF,
		/** The current server is not allowed, so the toggle state was left unchanged. */
		BLOCKED,
		/** Disabled mode is selected, so nothing was changed. */
		UNAVAILABLE
	}

	private final Supplier<AirJumpSettings> settings;
	private final Supplier<Optional<EditableSettings>> editable;
	private Scene scene = Scene.NONE;
	private boolean allowedWorldJoinedSinceStart = false;

	/**
	 * @param settings the settings that apply right now
	 * @param editable the settings the toggle key and the reset rules change right now, or none if nothing may change
	 *                 them
	 */
	public AirJumpController(final Supplier<AirJumpSettings> settings,
			final Supplier<Optional<EditableSettings>> editable) {
		this.settings = settings;
		this.editable = editable;
	}

	public Scene scene() {
		return this.scene;
	}

	/**
	 * Called when the player joins a world. On an allowed scene, restores the scene's default state if a reset rule
	 * applies: always with "reset on world exit", and for the first allowed world since the game started with
	 * "reset on game exit". Applying the reset on join instead of on exit lets it pick the next scene's default and
	 * also works after a crash. Disabled mode and settings without scene rules change nothing.
	 */
	public void onJoin(final Scene scene) {
		this.scene = scene;
		if (!this.isAllowed()) {
			return;
		}

		boolean firstWorld = !this.allowedWorldJoinedSinceStart;
		this.allowedWorldJoinedSinceStart = true;
		this.editable.get().ifPresent(settings -> {
			SceneRules rules = settings.sceneRules();
			if (rules != null && (rules.resetOnWorldExit() || (rules.resetOnGameExit() && firstWorld))) {
				settings.setEnabled(scene instanceof Scene.Singleplayer
						? rules.singleplayerDefault()
						: rules.multiplayerDefault());
			}
		});
	}

	public void onDisconnect() {
		this.scene = Scene.NONE;
	}

	/**
	 * Returns whether the local player may air jump now.
	 */
	public boolean isActive() {
		AirJumpSettings settings = this.settings.get();
		return settings.isEnabled() && this.isAllowed(settings);
	}

	/**
	 * Returns whether the multiplayer rules allow air jumps in the current scene.
	 */
	public boolean isAllowed() {
		return this.isAllowed(this.settings.get());
	}

	private boolean isAllowed(final AirJumpSettings settings) {
		SceneRules rules = settings.sceneRules();
		return switch (this.scene) {
			case Scene.None none -> false;
			case Scene.Singleplayer singleplayer -> true;
			case Scene.Multiplayer multiplayer -> rules == null || switch (rules.multiplayerMode()) {
				case DISABLED -> false;
				case WHITELIST -> isListed(rules.servers(), multiplayer.address());
				case BLACKLIST -> !isListed(rules.servers(), multiplayer.address());
			};
		};
	}

	/**
	 * Flips and saves the main toggle in the settings of the configuration mode. Disabled mode changes nothing, and
	 * the toggle stays unchanged on a server the multiplayer rules rule out.
	 */
	public ToggleResult toggle() {
		Optional<EditableSettings> editable = this.editable.get();
		if (editable.isEmpty()) {
			return ToggleResult.UNAVAILABLE;
		}
		if (this.scene instanceof Scene.Multiplayer && !this.isAllowed()) {
			return ToggleResult.BLOCKED;
		}
		EditableSettings settings = editable.get();
		boolean enabled = !settings.isEnabled();
		settings.setEnabled(enabled);
		return enabled ? ToggleResult.ON : ToggleResult.OFF;
	}

	private static boolean isListed(final List<String> servers, final @Nullable String address) {
		return address != null && servers.stream().anyMatch(entry -> ServerAddresses.matches(entry, address));
	}
}
