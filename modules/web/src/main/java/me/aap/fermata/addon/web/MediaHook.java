package me.aap.fermata.addon.web;

import static me.aap.fermata.addon.web.FermataJsInterface.JS_EVENT;
import static me.aap.fermata.addon.web.FermataJsInterface.JS_MEDIA_PLAYING;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;

import me.aap.utils.log.Log;

/**
 * The script, that tells the app when a video or audio of a page starts playing, and pauses
 * them, when another stream starts (see {@link me.aap.fermata.media.service.ExclusivePlayback}).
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
	static final String HOOK_JS = """
			(function() {
			  if (window.__fermataMedia) return;
			  var media = [];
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
			    if (m.paused || m.ended || m.muted || (m.volume === 0)) return;
			    try { %s(%d, location.href); } catch (err) {}
			  }
			  function pauseAll() {
			    document.querySelectorAll('video, audio').forEach(track);
			    media.forEach(function(m) { try { if (!m.paused) m.pause(); } catch (err) {} });
			    for (var i = 0; i < window.frames.length; i++) {
			      try { window.frames[i].postMessage({ fermataPause: true }, '*'); } catch (err) {}
			    }
			  }
			  document.addEventListener('playing', check, true);
			  document.addEventListener('volumechange', check, true);
			  var play = HTMLMediaElement.prototype.play;
			  HTMLMediaElement.prototype.play = function() {
			    // Elements outside of the document (e.g. new Audio()) or in a shadow root
			    if (media.indexOf(this) < 0) {
			      track(this);
			      this.addEventListener('playing', check);
			      this.addEventListener('volumechange', check);
			    }
			    return play.apply(this, arguments);
			  };
			  window.addEventListener('message', function(e) {
			    if (e.data && (e.data.fermataPause === true)) pauseAll();
			  });
			  window.__fermataMedia = { pauseAll: pauseAll };
			})()""".formatted(JS_EVENT, JS_MEDIA_PLAYING);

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
