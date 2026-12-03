package me.aap.fermata.media.service;

/**
 * Seeking by dragging across the screen, like the seek bar of a player: a drag over the whole
 * width moves through the whole video.
 * <p>
 * Used where a drag can't reach the player's own seek bar: in the car, Android Auto only reports
 * how far the finger has moved, not where it is (see {@code CarDisplay}).
 */
public final class DragSeek {
	private final float width;
	private float distance;
	private long start = -1;
	private long duration;

	/**
	 * @param width the width of the area, the drag is made in, i.e. the length of the seek bar
	 */
	public DragSeek(float width) {
		this.width = width;
	}

	/**
	 * Whether a drag is mostly horizontal, i.e. a seek, not a scroll.
	 */
	public static boolean isHorizontal(float distanceX, float distanceY) {
		return Math.abs(distanceX) > Math.abs(distanceY);
	}

	/**
	 * @param distanceX the distance, the finger has moved since the last call, as reported by
	 *                  {@code GestureDetector.OnGestureListener.onScroll()}: positive to the left
	 */
	public void scroll(float distanceX) {
		distance -= distanceX;
	}

	/**
	 * The position and duration of the video, when the drag has started, in milliseconds.
	 */
	public void start(long position, long duration) {
		this.duration = Math.max(0, duration);
		start = Math.max(0, Math.min(position, this.duration));
	}

	/**
	 * Whether the start position and the duration are known, so the video can be seeked.
	 */
	public boolean isReady() {
		return (start >= 0) && (duration > 0) && (width > 0);
	}

	/**
	 * @return the position to seek to, in milliseconds, or -1 if not {@link #isReady() ready}
	 */
	public long getPosition() {
		if (!isReady()) return -1;
		long pos = start + Math.round(distance / width * duration);
		return Math.max(0, Math.min(pos, duration));
	}
}
