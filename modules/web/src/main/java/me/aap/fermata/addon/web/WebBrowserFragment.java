package me.aap.fermata.addon.web;

import static android.os.Build.*;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static me.aap.utils.ui.activity.ActivityListener.FRAGMENT_CONTENT_CHANGED;
import static me.aap.fermata.addon.web.FermataWebClient.isYoutubeUri;
import static me.aap.fermata.util.Utils.dynCtx;

import android.content.Context;
import android.content.MutableContextWrapper;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.util.SparseArray;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import me.aap.fermata.BuildConfig;
import me.aap.fermata.FermataApplication;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.addon.web.yt.YoutubeFragment;
import me.aap.fermata.ui.activity.CarSessions;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityListener;
import me.aap.fermata.ui.activity.VoiceCommand;
import me.aap.fermata.ui.fragment.MainActivityFragment;
import me.aap.utils.function.BooleanConsumer;
import me.aap.utils.function.Supplier;
import me.aap.utils.log.Log;
import me.aap.utils.pref.BasicPreferenceStore;
import me.aap.utils.pref.PreferenceSet;
import me.aap.utils.pref.PreferenceStore;
import me.aap.utils.ui.UiUtils;
import me.aap.utils.ui.menu.OverlayMenu;
import me.aap.utils.ui.menu.OverlayMenuItem;
import me.aap.utils.ui.view.ToolBarView;

/**
 * @author Andrey Pavlenko
 */
@Keep
@SuppressWarnings("unused")
public class WebBrowserFragment extends MainActivityFragment
		implements OverlayMenu.SelectionHandler, MainActivityListener {
	// The pages of the phone UI, that is being created again, by the fragment id
	private static final SparseArray<WebSession> retained = new SparseArray<>();
	// How long the new UI may take to show a retained page, ms
	private static final long RETAIN_TIMEOUT = 60000;
	private boolean fullScreenOnResume;
	@Nullable
	private FrameLayout holder;
	@Nullable
	private WebSession session;

	@Override
	public int getFragmentId() {
		return me.aap.fermata.R.id.web_browser_fragment;
	}

	/**
	 * The pages of the streaming services and the Web browser have their own players and controls,
	 * the control panel is only for the media we play ourselves (My media, TV).
	 */
	@Override
	public boolean isControlPanelHidden() {
		return true;
	}

	/**
	 * The fragment view only holds the web page ({@link #createContentView}). In the car the page
	 * is shared by all the car apps ({@link CarSessions}) and moved to the app, where it's shown. On
	 * the phone it's moved to the new fragment, when the UI is created again, e.g. in the other mode
	 * (light or dark).
	 */
	@Nullable
	@Override
	public final View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
																 @Nullable Bundle savedInstanceState) {
		dynCtx(requireContext());
		holder = new FrameLayout(requireContext());
		holder.setLayoutParams(new ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		return holder;
	}

	@Override
	public final void onViewCreated(@NonNull View view, @Nullable Bundle state) {
		WebBrowserAddon addon = getAddon();
		if ((addon == null) || (holder == null)) return;
		MainActivityDelegate a = MainActivityDelegate.get(requireContext());
		boolean shared = BuildConfig.AUTO && a.isCarActivityNotMirror();
		int id = getFragmentId();

		if (shared && (CarSessions.get(id) instanceof WebSession s)) {
			Log.i("Reusing the web session of ", addon);
			session = s;
			claimSession();
			return;
		}

		if (!shared && (retained.get(id) != null)) {
			session = retained.get(id);
			retained.remove(id);
			claimSession();
			return;
		}

		MutableContextWrapper ctx = new MutableContextWrapper(requireContext());
		View content = createContentView(LayoutInflater.from(requireContext()).cloneInContext(ctx),
				holder, state);
		WebSession s = new WebSession(ctx, content);
		session = s;
		s.owner = this;
		if (shared) {
			CarSessions.put(id, s);
			CarSessions.setLast(id);
		}
		holder.addView(content);
		initContentView(content, state);
		registerListeners(a);
	}

	/**
	 * Creates the views of the web page.
	 */
	protected View createContentView(@NonNull LayoutInflater inflater, @NonNull ViewGroup container,
																	 @Nullable Bundle savedInstanceState) {
		return inflater.inflate(R.layout.browser, container, false);
	}

	/**
	 * Initializes the web view and loads the start page. Called once per session.
	 */
	protected void initContentView(@NonNull View view, @Nullable Bundle savedInstanceState) {
		WebBrowserAddon addon = getAddon();
		if (addon == null) return;
		FermataWebView webView = view.findViewById(R.id.browserWebView);
		ViewGroup fullScreenView = view.findViewById(R.id.browserFullScreenView);
		FermataWebClient webClient = new FermataWebClient();
		FermataChromeClient chromeClient = new FermataChromeClient(webView, fullScreenView);
		webView.init(addon, webClient, chromeClient);
		webView.loadUrl(addon.getLastUrl());
	}

	/**
	 * Whether this fragment shows the session. The fragments of the other car apps, showing the
	 * same service, are empty, until the service is opened there.
	 */
	protected boolean isSessionOwner() {
		WebSession s = session;
		return (s != null) && (s.owner == this);
	}

	@Override
	public boolean isKeptOnRecreate() {
		return isSessionOwner();
	}

	/**
	 * Keeps the page for the new UI. If it isn't shown there, the page is destroyed.
	 */
	private static void retain(int id, WebSession s) {
		retained.put(id, s);
		FermataApplication.get().getHandler().postDelayed(() -> {
			if (retained.get(id) != s) return;
			retained.remove(id);
			s.destroy();
		}, RETAIN_TIMEOUT);
	}

	/**
	 * Moves the web page to this fragment, keeping the page and the full screen state.
	 */
	private void claimSession() {
		WebSession s = session;
		FrameLayout h = holder;
		if ((s == null) || (h == null) || isDetached() || !isAdded()) return;
		if ((s.owner == this) && (s.content.getParent() == h)) return;

		MainActivityDelegate a = MainActivityDelegate.get(requireContext());
		WebBrowserFragment prev = s.owner;
		MainActivityDelegate pa = (prev != null) ? prev.getDelegate() : null;
		FermataChromeClient chrome = s.web.getWebChromeClient();
		boolean fullScreen = (chrome != null) && chrome.isFullScreen();
		Log.i("Moving the web session of ", s.web.getAddon(), " to ", a.getAppActivity(),
				", full screen: ", fullScreen);

		if (prev != null) {
			if (pa != null) {
				if (fullScreen) chrome.setFullScreen(pa, false);
				prev.unregisterListeners(pa);
			}
			prev.sessionMoved();
		}

		if (s.content.getParent() instanceof ViewGroup g) g.removeView(s.content);
		View elsewhere = h.findViewById(R.id.session_elsewhere);
		if (elsewhere != null) h.removeView(elsewhere);
		s.context.setBaseContext(requireContext());
		s.owner = this;
		if (!isHidden() && (CarSessions.get(getFragmentId()) == s)) CarSessions.setLast(getFragmentId());
		h.addView(s.content);
		s.web.hostChanged(pa, a);
		registerListeners(a);
		s.web.onResume();
		// A hidden page gets the full screen, when it's shown, see syncFullScreen()
		if (fullScreen && !isHidden()) chrome.setFullScreen(a, true);
		a.fireBroadcastEvent(FRAGMENT_CONTENT_CHANGED);
	}

	/**
	 * The page, moved here in the full screen mode, must be shown in the video mode. The body
	 * layout leaves the video mode, when the fragment is changed, i.e. right after the page has
	 * been moved to a newly created car app.
	 */
	private void syncFullScreen(MainActivityDelegate a) {
		if (!isSessionOwner() || isHidden() || (a.getActiveFragment() != this)) return;
		FermataChromeClient chrome = session.web.getWebChromeClient();
		if ((chrome != null) && chrome.isFullScreen() && !a.isVideoMode()) chrome.setFullScreen(a, true);
	}

	/**
	 * The session has been moved to another car app. Instead of the page, a hint is shown, tap
	 * moves the page back here.
	 */
	private void sessionMoved() {
		fullScreenOnResume = false;
		FrameLayout h = holder;
		if ((h == null) || (h.findViewById(R.id.session_elsewhere) != null)) return;
		h.addView(createElsewhereView(h.getContext()));
	}

	private View createElsewhereView(Context ctx) {
		LinearLayout l = new LinearLayout(ctx);
		l.setId(R.id.session_elsewhere);
		l.setOrientation(LinearLayout.VERTICAL);
		l.setGravity(Gravity.CENTER);
		l.setLayoutParams(new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		l.setBackgroundColor(ContextCompat.getColor(ctx, me.aap.fermata.R.color.dc_ground));
		l.setClickable(true);
		l.setFocusable(true);
		l.setOnClickListener(v -> claimSession());

		TextView title = new TextView(ctx);
		title.setText(me.aap.fermata.R.string.car_session_elsewhere);
		title.setTextColor(ContextCompat.getColor(ctx, me.aap.fermata.R.color.dc_cream));
		title.setTextSize(24);
		title.setGravity(Gravity.CENTER);
		title.setTypeface(ResourcesCompat.getFont(ctx, me.aap.fermata.R.font.plus_jakarta_sans_extrabold));
		l.addView(title);

		TextView sub = new TextView(ctx);
		sub.setText(me.aap.fermata.R.string.car_session_elsewhere_sub);
		sub.setTextColor(ContextCompat.getColor(ctx, me.aap.fermata.R.color.dc_muted));
		sub.setTextSize(17);
		sub.setGravity(Gravity.CENTER);
		sub.setPadding(0, UiUtils.toIntPx(ctx, 8), 0, 0);
		l.addView(sub);
		return l;
	}

	@Nullable
	private MainActivityDelegate getDelegate() {
		Context ctx = getContext();
		return (ctx == null) ? null : MainActivityDelegate.getActivityDelegate(ctx).peek();
	}

	@Override
	public void onHostShown() {
		if (!isHidden()) claimSession();
	}

	@Override
	public void onHiddenChanged(boolean hidden) {
		super.onHiddenChanged(hidden);
		if (!hidden) claimSession();
	}

	@Override
	public void onDestroyView() {
		WebSession s = session;
		session = null;
		holder = null;

		if ((s != null) && (s.owner == this)) {
			MainActivityDelegate a = getDelegate();
			if (a != null) unregisterListeners(a);
			s.owner = null;
			// Not shared (the phone): the page is gone with the fragment, unless the UI is created again
			if (CarSessions.get(getFragmentId()) != s) {
				if ((a != null) && a.isRecreating()) retain(getFragmentId(), s);
				else s.release();
			}
		}

		super.onDestroyView();
	}

	@Override
	public void onRefresh(BooleanConsumer refreshing) {
		FermataWebView v = getWebView();
		if (v != null) {
			FermataWebClient c = v.getWebViewClient();
			if (c != null) {
				c.loading = refreshing;
				v.reload();
			}
		}
	}

	@Override
	public void onPause() {
		super.onPause();
		if (!BuildConfig.AUTO) return;
		// The shared page stays in the full screen mode: it may be opened by another car app
		if (CarSessions.get(getFragmentId()) == session) return;
		FermataWebView v = getWebView();
		if (v == null) return;
		FermataChromeClient chrome = v.getWebChromeClient();
		if (chrome != null) {
			if (chrome.isFullScreen()) {
				chrome.exitFullScreen();
				fullScreenOnResume = true;
			} else {
				fullScreenOnResume = false;
			}
		}
	}

	@Override
	public void onResume() {
		super.onResume();
		if (!BuildConfig.AUTO) return;
		if (!isHidden()) claimSession();
		if (!fullScreenOnResume) return;
		fullScreenOnResume = false;
		FermataWebView v = getWebView();
		if (v == null) return;
		// Calling here onResume makes the video to not get freezed
		// when you switch to another app and go back to Fermata
		v.onResume();
		MainActivityDelegate.getActivityDelegate(getContext()).onSuccess(a -> a.post(() -> {
			FermataChromeClient chrome = v.getWebChromeClient();
			if (chrome != null) chrome.enterFullScreen();
		}));
	}

	protected void registerListeners(MainActivityDelegate a) {
		a.addBroadcastListener(this, MainActivityListener.ACTIVITY_DESTROY |
				MainActivityListener.FRAGMENT_CHANGED);
	}

	protected void unregisterListeners(MainActivityDelegate a) {
		a.removeBroadcastListener(this);
	}

	@Override
	public void onActivityEvent(MainActivityDelegate a, long e) {
		if (e == ACTIVITY_DESTROY) unregisterListeners(a);
		else if (e == FRAGMENT_CHANGED) a.post(() -> syncFullScreen(a));
	}

	@Override
	public void setInput(Object input) {
		loadUrl(input.toString());
	}

	public void loadUrl(String url) {
		if (Uri.parse(url).getScheme() == null) {
			url = getSearchUrl() + url;
		}

		FermataWebView v = getWebView();

		if (v != null) {
			if (!(this instanceof YoutubeFragment) && isYoutubeUri(Uri.parse(url)) &&
					AddonManager.get().hasAddon(me.aap.fermata.R.id.youtube_fragment)) {
				String u = url;
				MainActivityDelegate.getActivityDelegate(requireContext()).onSuccess(a -> {
					if (a.showFragment(me.aap.fermata.R.id.youtube_fragment) instanceof YoutubeFragment f)
						f.loadUrl(u);
				});
			} else {
				v.loadUrl(url);
			}
		} else {
			WebBrowserAddon addon = AddonManager.get().getAddon(WebBrowserAddon.class);
			if (addon != null) addon.setLastUrl(url);
		}
	}

	@Nullable
	public String getUrl() {
		WebView v = getWebView();
		return (v == null) ? null : v.getUrl();
	}

	@Override
	public boolean isRootPage() {
		FermataWebView v = getWebView();
		if ((v == null) || (v.getWebChromeClient() == null)) return true;
		return !v.getWebChromeClient().isFullScreen() && !v.canGoBack();
	}

	@Override
	public boolean onBackPressed() {
		FermataWebView v = getWebView();
		if (v == null) return false;
		FermataChromeClient chrome = v.getWebChromeClient();

		if ((chrome != null) && chrome.isFullScreen()) {
			chrome.exitFullScreen();
			return true;
		}

		if (v.canGoBack()) {
			v.goBack();
			return true;
		}

		return false;
	}

	@Override
	public ToolBarView.Mediator getToolBarMediator() {
		return WebToolBarMediator.getInstance();
	}

	/**
	 * The views of the web page, if shown by this fragment.
	 */
	@Nullable
	protected View getContentView() {
		WebSession s = session;
		return ((s != null) && (s.owner == this)) ? s.content : null;
	}

	@Nullable
	protected WebBrowserAddon getAddon() {
		return AddonManager.get().getAddon(WebBrowserAddon.class);
	}

	@Nullable
	protected FermataWebView getWebView() {
		View v = getContentView();
		return (v != null) ? v.findViewById(R.id.browserWebView) : null;
	}

	@Override
	public void contributeToNavBarMenu(OverlayMenu.Builder b) {
		WebBrowserAddon a = getAddon();
		FermataWebView v = getWebView();
		if ((a == null) || (v == null)) return;

		Context ctx = dynCtx(requireContext());
		Resources res = ctx.getResources();
		Resources.Theme theme = ctx.getTheme();
		b.addItem(me.aap.fermata.R.id.refresh,
				ResourcesCompat.getDrawable(res, me.aap.fermata.R.drawable.refresh, theme),
				res.getString(me.aap.fermata.R.string.refresh)).setHandler(this);

		if (isDesktopVersionSupported()) {
			b.addItem(R.id.desktop_version,
							ResourcesCompat.getDrawable(res, R.drawable.desktop, theme),
							res.getString(R.string.desktop_version)).setChecked(a.isDesktopVersion())
					.setHandler(this);
		}

		FermataChromeClient chrome = v.getWebChromeClient();
		if (chrome == null) return;

		if (!chrome.isFullScreen()) {
			if (chrome.canEnterFullScreen()) {
				b.addItem(R.id.fullscreen,
						ResourcesCompat.getDrawable(res, R.drawable.fullscreen, theme),
						res.getString(R.string.full_screen)).setHandler(this);
			}
		} else {
			b.addItem(R.id.fullscreen_exit,
					ResourcesCompat.getDrawable(res, R.drawable.fullscreen_exit, theme),
					res.getString(R.string.full_screen_exit)).setHandler(this);
		}

		b.addItem(me.aap.fermata.R.id.bookmarks,
				ResourcesCompat.getDrawable(res, me.aap.fermata.R.drawable.bookmark_filled, theme),
				res.getText(me.aap.fermata.R.string.bookmarks)).setSubmenu(this::bookmarksMenu);
	}

	protected boolean isDesktopVersionSupported() {
		return true;
	}

	@Override
	public boolean menuItemSelected(OverlayMenuItem item) {
		FermataWebView v = getWebView();
		if (v == null) return false;

		int id = item.getItemId();

		if (id == me.aap.fermata.R.id.refresh) {
			v.reload();
			return true;
		} else if (id == R.id.desktop_version) {
			WebBrowserAddon addon = getAddon();
			if (addon != null) addon.setDesktopVersion(!addon.isDesktopVersion());
			return true;
		} else if (id == R.id.fullscreen || id == R.id.fullscreen_exit) {
			FermataChromeClient chrome = v.getWebChromeClient();
			if (chrome == null) return false;
			if (id == R.id.fullscreen) chrome.enterFullScreen();
			else chrome.exitFullScreen();
			return true;
		}

		return false;
	}

	public void bookmarksMenu(OverlayMenu.Builder b) {
		WebBrowserAddon a = getAddon();
		if (a == null) return;

		b.addItem(me.aap.fermata.R.id.bookmark_create, me.aap.fermata.R.string.create_bookmark)
				.setSubmenu(this::createBookmark);
		int i = 0;

		for (Map.Entry<String, String> e : a.getBookmarks().entrySet()) {
			b.addItem(UiUtils.getArrayItemId(i++), e.getValue()).setData(e.getKey())
					.setHandler(this::bookmarkSelected);
		}
	}

	private void createBookmark(OverlayMenu.Builder b) {
		FermataWebView v = getWebView();
		if (v == null) return;
		PreferenceStore store = new BasicPreferenceStore();
		PreferenceStore.Pref<Supplier<String>> name = PreferenceStore.Pref.s("name", v.getTitle());
		PreferenceStore.Pref<Supplier<String>> url = PreferenceStore.Pref.s("url", v.getUrl());

		PreferenceSet set = new PreferenceSet();
		set.addStringPref(o -> {
			o.store = store;
			o.pref = name;
			o.title = me.aap.fermata.R.string.bookmark_name;
		});
		set.addStringPref(o -> {
			o.store = store;
			o.pref = url;
			o.title = R.string.url;
		});

		set.addToMenu(b, true);
		b.setCloseHandlerHandler(m -> {
			WebBrowserAddon a = getAddon();
			if (a != null) a.addBookmark(store.getStringPref(name), store.getStringPref(url));
		});
	}

	private boolean bookmarkSelected(OverlayMenuItem item) {
		if (item.isLongClick()) {
			String url = item.getData();
			item.getMenu().show(b ->
					b.addItem(me.aap.fermata.R.id.bookmark_remove, me.aap.fermata.R.string.remove_bookmark)
							.setHandler(i -> {
								WebBrowserAddon a = getAddon();
								if (a != null) a.removeBookmark(url);
								return true;
							})
			);
		} else {
			loadUrl(item.getData());
		}

		return true;
	}

	@Override
	public boolean isVoiceCommandsSupported() {
		return true;
	}

	@Override
	public void voiceCommand(VoiceCommand cmd) {
		String q = cmd.getQuery();

		if (cmd.isOpen()) {
			WebBrowserAddon a = getAddon();
			if (a != null) {
				for (Map.Entry<String, String> e : a.getBookmarks().entrySet()) {
					if (q.equalsIgnoreCase(e.getValue())) {
						loadUrl(e.getKey());
						return;
					}
				}
			}
		}

		try {
			var encoded =
					(VERSION.SDK_INT >= VERSION_CODES.TIRAMISU) ? URLEncoder.encode(q,
							StandardCharsets.UTF_8) :
							URLEncoder.encode(q, "UTF-8");
			var u = getSearchUrl() + encoded;
			loadUrl(u);
		} catch (UnsupportedEncodingException ex) {
			Log.e(ex, "Failed to encode query ", q);
		}
	}

	protected String getSearchUrl() {
		return "https://www.google.com/search?q=";
	}
}
