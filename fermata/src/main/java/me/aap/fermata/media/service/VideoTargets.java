package me.aap.fermata.media.service;

import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * The video views that can show the video of the media session, one per activity (the phone,
 * DashCinema and the other car apps). The one with the lowest priority value gets the video (the
 * car before the phone mirror). Of the views with that priority, the preferred one wins: the view
 * of the activity where the playback has been started. It stays preferred while its surface is
 * recreated, so the video comes back to it. Without a preferred view the one added last wins.
 */
final class VideoTargets<T> {
	private final List<Entry<T>> entries = new ArrayList<>(2);
	private WeakReference<T> preferred;

	/**
	 * @return false if the view is already there
	 */
	boolean add(T view, int priority) {
		for (Entry<T> e : entries) {
			if (e.view == view) return false;
		}
		entries.add(new Entry<>(view, priority));
		return true;
	}

	/**
	 * @return false if the view is not there
	 */
	boolean remove(T view) {
		for (int i = 0, n = entries.size(); i < n; i++) {
			if (entries.get(i).view == view) {
				entries.remove(i);
				return true;
			}
		}
		return false;
	}

	/**
	 * Remove the view and forget it, if it's the preferred one (its activity is destroyed).
	 *
	 * @return false if the view is not there
	 */
	boolean forget(T view) {
		if (getPreferred() == view) preferred = null;
		return remove(view);
	}

	void prefer(@Nullable T view) {
		preferred = (view == null) ? null : new WeakReference<>(view);
	}

	@Nullable
	T getPreferred() {
		return (preferred == null) ? null : preferred.get();
	}

	boolean isEmpty() {
		return entries.isEmpty();
	}

	@Nullable
	T get() {
		T pref = getPreferred();
		Entry<T> top = null;
		Entry<T> prefEntry = null;

		for (Entry<T> e : entries) {
			if ((top == null) || (e.priority <= top.priority)) top = e;
			if ((pref != null) && (e.view == pref)) prefEntry = e;
		}

		if (top == null) return null;
		if ((prefEntry != null) && (prefEntry.priority == top.priority)) return prefEntry.view;
		return top.view;
	}

	private record Entry<T>(T view, int priority) {}
}
