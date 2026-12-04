package com.urntt.airjump.compat.oneconfig;

import com.urntt.airjump.compat.OneConfigBridge;
import com.urntt.airjump.config.AirJumpConfigScreen;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.api.config.v1.ConfigEntrypoint;
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI;

/**
 * OneConfig's {@code oneconfig:config} entrypoint. OneConfig only calls it when it is installed, so this package is
 * the only place that may reference OneConfig classes.
 */
public final class OneConfigIntegration implements ConfigEntrypoint {
	@Override
	public void registerConfigs(final Context context) {
		AirJumpOneConfig config = context.register(new AirJumpOneConfig());
		// The mod's own screen holds the mode button, so OneConfig links to it.
		context.originalScreen(() -> AirJumpConfigScreen.open(Minecraft.getInstance()));

		// The mod's only OneConfig setting is the toggle on its card, so OneConfig opens on its mod list, which shows
		// the card, rather than on the mod's own page, which would have no options.
		OneConfigBridge.register(() -> config, OneConfigUI::open);
	}
}
