package me.aap.fermata.ui.activity;

import android.util.SparseArray;

import androidx.annotation.Nullable;

import me.aap.utils.function.BooleanConsumer;
import me.aap.utils.log.Log;

/**
 * One session per service (e.g. the YouTube web page) for all the car apps.
 * <p>
 * Each car app (DashCinema, YouTube, YouTube full screen, ...) has its own UI. Without sharing,
 * opening a service in another car app started a new session, while the old one was still
 * playing. A session is created by the first car UI, that opens the service, and is moved to
 * the UI, where the service is shown next. It is destroyed, when the car is disconnected.
 */
public final class CarSessions {
	private static final SparseArray<Session> sessions = new SparseArray<>();
	private static int last;

	private CarSessions() {
	}

	public interface Session {
		/**
		 * Whether a video or audio is playing in the session.
		 */
		void isPlaying(BooleanConsumer result);

		/**
		 * Pauses the video or audio, playing in the session.
		 */
		void pause();

		void destroy();
	}

	/**
	 * @param id the fragment id of the service
	 */
	@Nullable
	public static Session get(int id) {
		return sessions.get(id);
	}

	public static void put(int id, Session s) {
		sessions.put(id, s);
	}

	/**
	 * The service, shown last in the car. The media card continues it.
	 */
	public static void setLast(int id) {
		last = id;
	}

	public static int getLast() {
		return (sessions.get(last) != null) ? last : 0;
	}

	public static void remove(int id, Session s) {
		if (sessions.get(id) == s) sessions.remove(id);
	}

	public static boolean isEmpty() {
		return sessions.size() == 0;
	}

	public static void forEach(Visitor v) {
		for (int i = 0, n = sessions.size(); i < n; i++) v.visit(sessions.keyAt(i), sessions.valueAt(i));
	}

	public static void destroyAll() {
		if (sessions.size() == 0) return;
		Log.i("Destroying ", sessions.size(), " car sessions");
		var all = sessions.clone();
		sessions.clear();
		last = 0;
		for (int i = 0, n = all.size(); i < n; i++) {
			try {
				all.valueAt(i).destroy();
			} catch (Exception err) {
				Log.e(err, "Failed to destroy session");
			}
		}
	}

	public interface Visitor {
		void visit(int id, Session s);
	}
}
