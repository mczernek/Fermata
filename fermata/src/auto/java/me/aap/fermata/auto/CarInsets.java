package me.aap.fermata.auto;

import androidx.annotation.NonNull;

/**
 * The edges of the car surface, covered by the car UI: the navigation panel of Android Auto, that
 * may be on any edge, and the side panel of the split screen (e.g. the media card).
 * <p>
 * Android Auto only reports the visible area of the surface, that also excludes its own buttons,
 * while they are shown: the action strip (Menu) reduces it at the top and the map action strip
 * (Pan, not on touch screens) on the right. They are small, fade out after 10 seconds and come
 * back on every touch, so the content stays below them and doesn't move. The covered edges are
 * taken from the areas, reported while the buttons are hidden, i.e. with the smallest top inset.
 */
final class CarInsets {
	/**
	 * The typical and the maximum height of the action strip, including its margins.
	 */
	private static final int STRIP_DP = 72;
	private static final int MAX_STRIP_DP = 96;
	/**
	 * A larger part of the screen is not covered by the navigation panel, but by a split screen pane.
	 */
	private static final float PANE_THRESHOLD = 0.25f;
	private int width;
	private int height;
	private float density = 1f;
	private int left;
	private int top;
	private int right;
	private int bottom;
	/**
	 * Whether an area has been reported for the current surface.
	 */
	private boolean known;
	/**
	 * Whether {@link #top} is known to be measured without the action strip.
	 */
	private boolean topExact;

	record Insets(int left, int top, int right, int bottom) {
		static final Insets NONE = new Insets(0, 0, 0, 0);
	}

	/**
	 * The previous insets are kept, until the visible area of the new surface is reported.
	 */
	void setSurface(int width, int height, float density) {
		if ((this.width == width) && (this.height == height) && (this.density == density)) return;
		this.width = width;
		this.height = height;
		this.density = density;
		known = false;
	}

	/**
	 * The visible area in the coordinates of the surface, as reported by Android Auto.
	 */
	void setVisibleArea(int areaLeft, int areaTop, int areaRight, int areaBottom) {
		if ((width <= 0) || (height <= 0) || (areaRight <= areaLeft) || (areaBottom <= areaTop)) return;
		int l = Math.max(0, areaLeft);
		int t = Math.max(0, areaTop);
		int r = Math.max(0, width - areaRight);
		int b = Math.max(0, height - areaBottom);

		if (!known || (l != left) || (b != bottom) || isPanelMoved(t, r)) {
			// Only another edge has been changed, if the top is the same or the buttons are added to it. If
			// it's a coincidence, the next area, reported without the buttons, has a smaller top inset.
			topExact = known && topExact && (t >= top) && (t <= top + MAX_STRIP_DP * density);
			if (!topExact) top = t;
			known = true;
			left = l;
			right = r;
			bottom = b;
		} else if (t <= top) {
			if (t < top) topExact = true;
			top = t;
			right = r;
		} else {
			// The buttons are shown again
			topExact = true;
		}
	}

	/**
	 * The buttons only add to the insets and not more than their size. Any other change means that
	 * the navigation panel or the split screen pane has been moved, opened or closed.
	 */
	private boolean isPanelMoved(int t, int r) {
		if (t <= top) return false;
		float max = MAX_STRIP_DP * density;
		return (r < right) || (r > right + max) || (t > top + max);
	}

	/**
	 * The insets of the content: nothing is under the car UI.
	 */
	@NonNull
	Insets getContentInsets() {
		int t = top;
		if (!topExact) {
			// Most likely with the action strip, that is always shown at the start
			t = (t <= MAX_STRIP_DP * density) ? 0 : t - Math.round(STRIP_DP * density);
		}
		return new Insets(left, t, right, bottom);
	}

	/**
	 * The insets of a full screen video: the largest area, that is not under the navigation panel and
	 * has the same center as the screen. Next to a split screen pane, the video is centered in the
	 * remaining part of the screen.
	 */
	@NonNull
	Insets getVideoInsets() {
		Insets i = getContentInsets();
		int x = Math.max(i.left, i.right);
		int y = Math.max(i.top, i.bottom);
		boolean paneX = x > width * PANE_THRESHOLD;
		boolean paneY = y > height * PANE_THRESHOLD;
		return new Insets(paneX ? i.left : x, paneY ? i.top : y, paneX ? i.right : x,
				paneY ? i.bottom : y);
	}
}
