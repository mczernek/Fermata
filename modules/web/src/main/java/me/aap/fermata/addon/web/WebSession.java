package me.aap.fermata.addon.web;

import android.content.MutableContextWrapper;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import me.aap.fermata.ui.activity.CarSessions;
import me.aap.utils.function.BooleanConsumer;
import me.aap.utils.log.Log;

/**
 * The web page of a service (the web view and its full screen view), shared by all the car apps.
 * <p>
 * The views are created with a {@link MutableContextWrapper}, so they can be moved to the UI of
 * another car app: the context is switched to the new UI, so the views find its activity
 * delegate.
 *
 * @see CarSessions
 */
final class WebSession implements CarSessions.Session {
	private static final String IS_PLAYING_JS = """
			(function() {
			  var m = document.querySelectorAll('video, audio');
			  for (var i = 0; i < m.length; i++) {
			    if (!m[i].paused && !m[i].ended && (m[i].readyState > 2)) return true;
			  }
			  return false;
			})()""";
	final MutableContextWrapper context;
	final View content;
	final FermataWebView web;
	@Nullable
	WebBrowserFragment owner;

	WebSession(MutableContextWrapper context, View content) {
		this.context = context;
		this.content = content;
		web = findWebView(content);
		if (web == null) throw new IllegalArgumentException("No web view in " + content);
	}

	@Nullable
	private static FermataWebView findWebView(View v) {
		if (v instanceof FermataWebView w) return w;
		if (v instanceof ViewGroup g) {
			for (int i = 0, n = g.getChildCount(); i < n; i++) {
				FermataWebView w = findWebView(g.getChildAt(i));
				if (w != null) return w;
			}
		}
		return null;
	}

	@Override
	public void isPlaying(BooleanConsumer result) {
		try {
			web.evaluateJavascript(IS_PLAYING_JS, r -> result.accept("true".equals(r)));
		} catch (Exception err) {
			Log.e(err, "Failed to check the playback state");
			result.accept(false);
		}
	}

	@Override
	public void pause() {
		Log.i("Pausing web session ", web.getAddon());
		web.evaluateJavascript(
				"document.querySelectorAll('video, audio').forEach(function(m) { m.pause(); })", null);
	}

	/**
	 * Removes the listeners. The web view is not destroyed, the phone UI keeps the old behavior.
	 */
	void release() {
		WebBrowserAddon a = web.getAddon();
		if (a != null) a.getPreferenceStore().removeBroadcastListener(web);
	}

	@Override
	public void destroy() {
		Log.i("Destroying web session ", web.getAddon());
		release();
		owner = null;
		if (content.getParent() instanceof ViewGroup g) g.removeView(content);
		web.stopLoading();
		web.loadUrl("about:blank");
		web.destroy();
	}
}
