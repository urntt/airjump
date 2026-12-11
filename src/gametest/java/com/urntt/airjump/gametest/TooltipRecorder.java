package com.urntt.airjump.gametest;

import org.jspecify.annotations.Nullable;

/**
 * The last tooltip vanilla drew, as {@code GuiGraphicsExtractorMixin} records it, so that tests can check where a
 * tooltip ends up on the screen.
 */
public final class TooltipRecorder {
	private static volatile @Nullable Frame last;

	private TooltipRecorder() {
	}

	/**
	 * A tooltip's visible frame in GUI coordinates (the text plus vanilla's padding), the size of the screen it was
	 * drawn on, and its number of lines.
	 */
	public record Frame(int left, int top, int right, int bottom, int screenWidth, int screenHeight, int lines) {
		public boolean fitsOnScreen() {
			return this.left >= 0 && this.top >= 0 && this.right <= this.screenWidth && this.bottom <= this.screenHeight;
		}
	}

	public static void record(final Frame frame) {
		last = frame;
	}

	public static @Nullable Frame last() {
		return last;
	}

	public static void clear() {
		last = null;
	}
}
