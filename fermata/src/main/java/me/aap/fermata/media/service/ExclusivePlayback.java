package me.aap.fermata.media.service;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Only one stream plays at a time. Everything that can play on its own registers a {@link Player}:
 * the media session (My media, TV, YouTube) and the page of every web service (TVP VOD, Disney+,
 * the web browser, ...). When one of them starts, all the others are paused.
 * <p>
 * The players are referenced weakly, so a player that is gone without
 * {@link #unregister(Player)} is just forgotten. Must be used on the main thread.
 */
public final class ExclusivePlayback {
	private static final List<WeakReference<Player>> players = new ArrayList<>();

	private ExclusivePlayback() {
	}

	public interface Player {
		/**
		 * Pauses the playback, if anything is playing.
		 */
		void pause();

		/**
		 * Whether the playback, started by the source, is this player's own, e.g. the media engine
		 * of a web page is the page's own. The player is not paused then.
		 */
		default boolean isSource(Object source) {
			return source == this;
		}
	}

	public static void register(Player p) {
		for (Iterator<WeakReference<Player>> it = players.iterator(); it.hasNext(); ) {
			Player r = it.next().get();
			if (r == p) return;
			if (r == null) it.remove();
		}
		players.add(new WeakReference<>(p));
	}

	public static void unregister(Player p) {
		for (Iterator<WeakReference<Player>> it = players.iterator(); it.hasNext(); ) {
			Player r = it.next().get();
			if ((r == null) || (r == p)) it.remove();
		}
	}

	/**
	 * The source has started playing: pauses all the players, except the source itself.
	 *
	 * @param source the player or an object, identifying it, e.g. a media engine
	 */
	public static void started(Object source) {
		List<Player> others = new ArrayList<>(players.size());
		for (Iterator<WeakReference<Player>> it = players.iterator(); it.hasNext(); ) {
			Player p = it.next().get();
			if (p == null) it.remove();
			else if (!isSame(p, source)) others.add(p);
		}
		// Pausing may register or unregister players
		for (Player p : others) p.pause();
	}

	private static boolean isSame(Player p, Object source) {
		if ((p == source) || p.isSource(source)) return true;
		return (source instanceof Player s) && s.isSource(p);
	}

	static int size() {
		int n = 0;
		for (WeakReference<Player> r : players) if (r.get() != null) n++;
		return n;
	}

	static void clear() {
		players.clear();
	}
}
