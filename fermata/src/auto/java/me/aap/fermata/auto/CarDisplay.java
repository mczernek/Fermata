package me.aap.fermata.auto;

import static android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY;
import static android.os.SystemClock.uptimeMillis;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;

import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.Surface;

import static me.aap.utils.ui.UiUtils.ID_NULL;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;

import me.aap.fermata.FermataApplication;
import me.aap.fermata.media.engine.MediaEngine;
import me.aap.fermata.media.service.DragSeek;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.NightMode;
import me.aap.utils.function.Cancellable;
import me.aap.utils.log.Log;

/**
 * A private virtual display, rendering the Fermata UI ({@link CarDisplayHost}) to a car surface.
 * <p>
 * Android Auto gives navigation apps a surface, covering the whole car screen. Instead of
 * mirroring the phone screen (see {@link MirrorDisplay}), the Fermata UI is shown on a virtual
 * display, backed by this surface. The car touch events are delivered to the UI directly,
 * so neither screen capture nor accessibility/root based input injection is required.
 */
public final class CarDisplay {
	private static final long SCROLL_UP_DELAY = 300;
	/**
	 * How often the video is seeked, while it's dragged.
	 */
	private static final long SEEK_INTERVAL = 250;
	private static CarDisplay instance;
	private CarInsets insets = new CarInsets();
	@Nullable
	private VirtualDisplay vd;
	@Nullable
	private Surface surface;
	private int width;
	private int height;
	@Nullable
	private CarDisplayHost host;
	@Nullable
	private InputHost inputHost;
	@Nullable
	private String initialAddon;
	@Nullable
	private Class<?> carApp;
	private boolean showLast;
	/**
	 * The mode of Android Auto, null if it is not known.
	 */
	@Nullable
	private Boolean darkMode;
	@Nullable
	private CarInputEditText activeInput;
	private Cancellable scrollUp = Cancellable.CANCELED;
	private long scrollDownTime;
	private long scrollMoveTime;
	private float scrollX;
	private float scrollY;
	@Nullable
	private VideoSeek seek;

	private CarDisplay() {
	}

	public static CarDisplay get() {
		if (instance == null) instance = new CarDisplay();
		return instance;
	}

	/**
	 * Receives the input requests, i.e. shows the car keyboard.
	 */
	public interface InputHost {
		void startInput(CarInputEditText et);

		void stopInput(CarInputEditText et);
	}

	/**
	 * One of the split screen apps is opened. Android Auto moves the full screen app to the small
	 * pane next to it (closing it doesn't help: Android Auto opens it again). The full screen app
	 * shows a hint instead of its content, until it is tapped or opened again.
	 *
	 * @return the fragment, shown by the full screen app, or ID_NULL
	 */
	@IdRes
	public int suspend() {
		var h = host;
		if (h == null) return ID_NULL;
		h.suspend();
		return h.getActiveFragmentId();
	}

	/**
	 * Binds the display to a car session, that receives the input requests.
	 * <p>
	 * Each of the full screen car apps has its own session, but all of them share the same
	 * display and UI. The apps only differ in the screen, shown when the app is opened.
	 *
	 * @param addon the class name of the addon to show, or null to keep the current screen
	 */
	public void attach(InputHost session, @Nullable String addon, Class<?> carApp,
										 boolean mediaCard) {
		inputHost = session;
		this.carApp = carApp;
		// The media card: continue the service, shown last
		if (mediaCard) {
			addon = null;
			showLast = true;
		}
		if (host != null) {
			host.setMediaCardTarget(carApp);
			if (mediaCard) {
				showLast = false;
				host.showLastSession();
			}
		}
		if (host != null) host.showAddon(addon);
		else initialAddon = addon;
	}

	/**
	 * Closes the display, unless it has already been taken over by another session.
	 */
	public void detach(InputHost session) {
		if (inputHost != session) return;
		inputHost = null;
		close();
	}

	public void setSurface(Surface surface, int width, int height, int dpi) {
		this.surface = surface;
		this.width = width;
		this.height = height;
		insets.setSurface(width, height, dpi / 160f);

		if (vd == null) {
			var dm = FermataApplication.get().getSystemService(DisplayManager.class);
			vd = dm.createVirtualDisplay("Fermata Car Display", width, height, dpi, surface,
					VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
			if (vd == null) {
				Log.e("Failed to create virtual display");
				return;
			}
			Log.i("Virtual display created: ", vd.getDisplay());
		} else {
			vd.resize(width, height, dpi);
			vd.setSurface(surface);
			if (host != null) host.setWindowSize(width, height);
		}

		if (host == null) {
			createHost(vd, initialAddon, ID_NULL);
			if (showLast) {
				showLast = false;
				host.showLastSession();
			}
		}
	}

	private void createHost(VirtualDisplay vd, @Nullable String addon, @IdRes int fragmentId) {
		host = new CarDisplayHost(vd.getDisplay(), addon, fragmentId, getUiMode());
		host.setWindowSize(width, height);
		host.getWindow().getDecorView().post(() -> {
			if (host != null) host.setInsets(insets);
		});
	}

	/**
	 * Creates the UI again on the same screen, e.g. in the other mode (light or dark). The pages of
	 * the services are not reloaded, see {@link me.aap.fermata.ui.activity.CarSessions}.
	 */
	void recreateHost(CarDisplayHost h) {
		if ((h != host) || (vd == null)) return;
		finishScroll();
		int id = h.getActiveFragmentId();
		int[] kept = h.getKeptFragments();
		host = null;
		h.destroy(true);
		createHost(vd, null, id);
		host.restoreKeptFragments(kept);
	}

	/**
	 * The light or dark mode of Android Auto.
	 */
	public void setDarkMode(boolean dark) {
		if ((darkMode != null) && (darkMode == dark)) return;
		Log.i("Car dark mode: ", dark);
		darkMode = dark;
		if (host != null) host.updateNightMode(getUiMode());
	}

	private int getUiMode() {
		int mode = FermataApplication.get().getResources().getConfiguration().uiMode;
		return (darkMode == null) ? mode : NightMode.setNight(mode, darkMode);
	}

	public void releaseSurface(Surface surface) {
		if (this.surface != surface) return;
		this.surface = null;
		if (vd != null) vd.setSurface(null);
	}

	/**
	 * The area of the surface, that is not covered by the car UI.
	 * <p>
	 * The surface is also under the navigation panel of Android Auto and the side panel of the split
	 * screen, e.g. the media card. The content is moved out of them, see {@link CarInsets}.
	 */
	public void setVisibleArea(Rect area) {
		insets.setVisibleArea(area.left, area.top, area.right, area.bottom);
		if (host != null) host.setInsets(insets);
	}

	private CarInsets.Insets getInsets() {
		return (host != null) ? host.getInsets() : CarInsets.Insets.NONE;
	}

	@Nullable
	Class<?> getCarApp() {
		return carApp;
	}

	public boolean isOpen() {
		return host != null;
	}

	public void close() {
		scrollUp.cancel();
		if (seek != null) seek.cancel();
		seek = null;
		var h = host;
		host = null;
		if (h != null) {
			h.destroy(false);
			CarService.scheduleIdleCheck();
		}
		// The display is kept for the next full screen app: the web views of the sessions are bound
		// to the display, they were created on, and render with the wrong density on another one
		if (vd != null) vd.setSurface(null);
		surface = null;
		activeInput = null;
	}

	/**
	 * Releases the display, when the car is disconnected.
	 */
	public void releaseDisplay() {
		if ((host != null) || (vd == null)) return;
		vd.release();
		vd = null;
		// The next car may have another screen layout
		insets = new CarInsets();
	}

	public void menu() {
		if (host != null) host.menu();
	}

	public void click(float x, float y) {
		finishScroll();
		long time = uptimeMillis();
		if (!dispatch(time, time, ACTION_DOWN, x, y)) return;
		// Give the views a chance to show the pressed state
		FermataApplication.get().getHandler()
				.postDelayed(() -> dispatch(time, uptimeMillis(), ACTION_UP, x, y), 50);
	}

	/**
	 * Android Auto delivers the scroll distances, but not the touch position. Emulate a drag,
	 * starting at the center of the content.
	 * <p>
	 * The drag can't start on the seek bar of a video in full screen, so a horizontal drag over
	 * the full screen video of YouTube seeks it, like its seek bar does (see {@link DragSeek}).
	 */
	public void scroll(float distanceX, float distanceY) {
		long time = uptimeMillis();
		scrollUp.cancel();

		if (seek != null) {
			seek.scroll(distanceX);
			scrollUp = FermataApplication.get().getHandler().schedule(this::finishScroll, SCROLL_UP_DELAY);
			return;
		}

		if ((scrollDownTime == 0) && DragSeek.isHorizontal(distanceX, distanceY)) {
			MediaEngine eng = getSiteVideoEngine();

			if (eng != null) {
				var in = getInsets();
				seek = new VideoSeek(eng, width - in.left() - in.right());
				seek.scroll(distanceX);
				scrollUp = FermataApplication.get().getHandler().schedule(this::finishScroll, SCROLL_UP_DELAY);
				return;
			}
		}

		if (scrollDownTime == 0) {
			var in = getInsets();
			scrollX = in.left() + (width - in.left() - in.right()) / 2f;
			scrollY = in.top() + (height - in.top() - in.bottom()) / 2f;
			if (!dispatch(time, time, ACTION_DOWN, scrollX, scrollY)) return;
			scrollDownTime = time;
		}

		scrollMoveTime = time;
		scrollX -= distanceX;
		scrollY -= distanceY;
		dispatch(scrollDownTime, time, ACTION_MOVE, scrollX, scrollY);
		scrollUp = FermataApplication.get().getHandler().schedule(this::finishScroll, SCROLL_UP_DELAY);
	}

	public void fling(float velocityX, float velocityY) {
		if (seek != null) {
			finishScroll();
			return;
		}
		if (scrollDownTime == 0) return;
		scrollUp.cancel();
		// A short, fast move right before the UP event makes the view fling with the same velocity
		long dt = 10;
		long time = Math.max(uptimeMillis(), scrollMoveTime + dt);
		scrollX += velocityX * dt / 1000f;
		scrollY += velocityY * dt / 1000f;
		dispatch(scrollDownTime, time, ACTION_MOVE, scrollX, scrollY);
		dispatch(scrollDownTime, time, ACTION_UP, scrollX, scrollY);
		scrollDownTime = 0;
	}

	private void finishScroll() {
		scrollUp.cancel();
		scrollUp = Cancellable.CANCELED;
		if (seek != null) {
			seek.finish();
			seek = null;
		}
		if (scrollDownTime == 0) return;
		dispatch(scrollDownTime, uptimeMillis(), ACTION_UP, scrollX, scrollY);
		scrollDownTime = 0;
	}

	void startInput(CarInputEditText et) {
		if (activeInput == et) return;
		var host = inputHost;
		if (host == null) return;
		activeInput = et;
		host.startInput(et);
	}

	void stopInput(CarInputEditText et) {
		if (activeInput != et) return;
		activeInput = null;
		var host = inputHost;
		if (host != null) host.stopInput(et);
	}

	/**
	 * Called by the input host, when the car keyboard is closed.
	 */
	public void inputFinished(CarInputEditText et) {
		if (activeInput == et) activeInput = null;
	}

	boolean isInputActive(CarInputEditText et) {
		return activeInput == et;
	}

	@Nullable
	private MediaEngine getSiteVideoEngine() {
		var h = host;
		MainActivityDelegate d = (h != null) ? h.getActivityDelegate().peek() : null;
		return (d != null) ? d.getSiteVideoEngine() : null;
	}

	/**
	 * Seeks the full screen video by a horizontal drag. The video is seeked while it's dragged,
	 * at most every {@link #SEEK_INTERVAL}, so the frames show where the drag is.
	 */
	private final class VideoSeek {
		private final MediaEngine engine;
		private final DragSeek drag;
		private Cancellable pending = Cancellable.CANCELED;
		private long lastSeek;
		private long lastPosition = -1;
		private boolean finished;

		VideoSeek(MediaEngine engine, float width) {
			this.engine = engine;
			drag = new DragSeek(width);
			engine.getPosition().and(engine.getDuration()).main().onCompletion((h, err) -> {
				if (err != null) {
					Log.e(err, "Failed to get the video position");
					return;
				}
				drag.start(h.value1, h.value2);
				if (finished) seek();
				else schedule();
			});
		}

		void scroll(float distanceX) {
			drag.scroll(distanceX);
			schedule();
		}

		void finish() {
			finished = true;
			pending.cancel();
			seek();
		}

		void cancel() {
			finished = true;
			pending.cancel();
		}

		private void schedule() {
			if (finished || !drag.isReady() || (pending != Cancellable.CANCELED)) return;
			long delay = Math.max(0, lastSeek + SEEK_INTERVAL - uptimeMillis());
			pending = FermataApplication.get().getHandler().schedule(() -> {
				pending = Cancellable.CANCELED;
				if (!finished) seek();
			}, delay);
		}

		private void seek() {
			long pos = drag.getPosition();
			if ((pos < 0) || (pos == lastPosition)) return;
			// The video is no longer in full screen or another engine has started meanwhile
			if (getSiteVideoEngine() != engine) return;
			var h = host;
			MainActivityDelegate d = (h != null) ? h.getActivityDelegate().peek() : null;
			if (d == null) return;
			lastSeek = uptimeMillis();
			lastPosition = pos;
			d.getMediaSessionCallback().onSeekTo(pos);
		}
	}

	private boolean dispatch(long downTime, long eventTime, int action, float x, float y) {
		var h = host;
		if (h == null) return false;
		var e = MotionEvent.obtain(downTime, eventTime, action, x, y, 0);
		e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
		try {
			return h.dispatchTouchEvent(e);
		} catch (Exception err) {
			Log.e(err, "Failed to dispatch event ", e);
			return false;
		} finally {
			e.recycle();
		}
	}
}
