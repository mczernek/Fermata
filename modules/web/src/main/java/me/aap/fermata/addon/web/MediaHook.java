package me.aap.fermata.addon.web;

import static me.aap.fermata.addon.web.FermataJsInterface.JS_EVENT;
import static me.aap.fermata.addon.web.FermataJsInterface.JS_MEDIA_PAUSED;
import static me.aap.fermata.addon.web.FermataJsInterface.JS_MEDIA_PLAYING;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;

import me.aap.utils.log.Log;

/**
 * The script, that tells the app when a video or audio of a page starts playing and when it's
 * paused (for the media card in the car, see
 * {@link me.aap.fermata.media.service.MediaSessionCallback.ExternalPlayback}), and pauses
 * them, when another stream starts (see {@link me.aap.fermata.media.service.ExclusivePlayback}),
 * and resumes them from the media card.
 * <p>
 * It's injected at the document start into every frame, so the players in iframes (used by many
 * streaming sites) are found too. Where that's not supported, it's injected into the main frame
 * when the page is loaded.
 */
final class MediaHook {
	/**
	 * Pauses the media of the page and asks all its frames to do the same.
	 */
	static final String PAUSE_JS = """
			(function() {
			  if (window.__fermataMedia) { window.__fermataMedia.pauseAll(); return; }
			  document.querySelectorAll('video, audio').forEach(function(m) { m.pause(); });
			})()""";
	/**
	 * Resumes the media of the page, paused by {@link #PAUSE_JS} or on the page.
	 */
	static final String RESUME_JS = """
			(function() {
			  if (window.__fermataMedia) window.__fermataMedia.resumeAll();
			})()""";
	static final String HOOK_JS = """
			(function() {
			  if (window.__fermataMedia) return;
			  var media = [];
			  // Paused by pauseAll() or the last one, that has been playing
			  var resumable = [];
			  var last = null;
			  function audible(m) {
			    return !m.paused && !m.ended && !m.muted && (m.volume !== 0);
			  }
			  function track(m) {
			    if (media.indexOf(m) >= 0) return;
			    if (media.length > 32) {
			      media = media.filter(function(e) { return e.isConnected || !e.paused; });
			    }
			    media.push(m);
			  }
			  function check(e) {
			    var m = e.target;
			    if (!(m instanceof HTMLMediaElement) || e.__fermataSeen) return;
			    e.__fermataSeen = true;
			    track(m);
			    // Muted previews (e.g. on the home page of a service) do not count
			    if (!audible(m)) return;
			    last = m;
			    try { %1$s(%2$d, location.href); } catch (err) {}
			  }
			  function paused(e) {
			    var m = e.target;
			    if (!(m instanceof HTMLMediaElement) || e.__fermataSeen || (m !== last)) return;
			    e.__fermataSeen = true;
			    if (media.some(audible)) return;
			    try { %1$s(%3$d, location.href); } catch (err) {}
			  }
			  function pauseAll() {
			    document.querySelectorAll('video, audio').forEach(track);
			    var playing = media.filter(function(m) { return !m.paused; });
			    if (playing.length > 0) resumable = playing;
			    playing.forEach(function(m) { try { m.pause(); } catch (err) {} });
			    for (var i = 0; i < window.frames.length; i++) {
			      try { window.frames[i].postMessage({ fermataPause: true }, '*'); } catch (err) {}
			    }
			  }
			  function resumeAll() {
			    var r = resumable.filter(function(m) { return m.paused; });
			    if ((r.length === 0) && last && last.paused && !last.ended) r = [last];
			    resumable = [];
			    r.forEach(function(m) { try { m.play(); } catch (err) {} });
			    for (var i = 0; i < window.frames.length; i++) {
			      try { window.frames[i].postMessage({ fermataResume: true }, '*'); } catch (err) {}
			    }
			  }
			  document.addEventListener('playing', check, true);
			  document.addEventListener('volumechange', check, true);
			  document.addEventListener('pause', paused, true);
			  document.addEventListener('ended', paused, true);
			  var play = HTMLMediaElement.prototype.play;
			  HTMLMediaElement.prototype.play = function() {
			    // Elements outside of the document (e.g. new Audio()) or in a shadow root
			    if (media.indexOf(this) < 0) {
			      track(this);
			      this.addEventListener('playing', check);
			      this.addEventListener('volumechange', check);
			      this.addEventListener('pause', paused);
			      this.addEventListener('ended', paused);
			    }
			    return play.apply(this, arguments);
			  };
			  window.addEventListener('message', function(e) {
			    if (e.data && (e.data.fermataPause === true)) pauseAll();
			    else if (e.data && (e.data.fermataResume === true)) resumeAll();
			  });
			  window.__fermataMedia = { pauseAll: pauseAll, resumeAll: resumeAll };
			})()""".formatted(JS_EVENT, JS_MEDIA_PLAYING, JS_MEDIA_PAUSED);

	private MediaHook() {
	}

	/**
	 * @return true if the script is injected at the document start, false if it must be injected
	 * when a page is loaded
	 */
	static boolean install(FermataWebView web) {
		if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return false;
		try {
			WebViewCompat.addDocumentStartJavaScript(web, HOOK_JS, Collections.singleton("*"));
			return true;
		} catch (Exception err) {
			Log.e(err, "Failed to add the media script");
			return false;
		}
	}
}
