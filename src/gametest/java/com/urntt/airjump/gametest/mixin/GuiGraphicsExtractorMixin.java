package com.urntt.airjump.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.urntt.airjump.gametest.TooltipRecorder;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Test-only: records where vanilla draws each tooltip, so that tests can check that it stays on the screen. Vanilla
 * places the tooltip's text where its positioner says and draws the visible frame around it with a fixed padding.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
	@WrapOperation(method = "tooltip", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"))
	private Vector2ic airjump$recordTooltip(final ClientTooltipPositioner positioner, final int screenWidth,
			final int screenHeight, final int x, final int y, final int textWidth, final int textHeight,
			final Operation<Vector2ic> original, @Local(argsOnly = true) final List<ClientTooltipComponent> lines) {
		Vector2ic text = original.call(positioner, screenWidth, screenHeight, x, y, textWidth, textHeight);
		TooltipRecorder.record(new TooltipRecorder.Frame(
				text.x() - TooltipRenderUtil.PADDING_LEFT,
				text.y() - TooltipRenderUtil.PADDING_TOP,
				text.x() + textWidth + TooltipRenderUtil.PADDING_RIGHT,
				text.y() + textHeight + TooltipRenderUtil.PADDING_BOTTOM,
				screenWidth,
				screenHeight,
				lines.size()));
		return text;
	}
}
