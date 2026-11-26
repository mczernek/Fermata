package me.aap.fermata.auto;

import static android.app.PendingIntent.FLAG_IMMUTABLE;
import static android.app.PendingIntent.FLAG_UPDATE_CURRENT;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.google.android.apps.auto.sdk.CarActivity;
import com.google.android.apps.auto.sdk.CarActivityService;

import me.aap.fermata.FermataApplication;
import me.aap.fermata.media.service.FermataMediaServiceConnection;
import me.aap.fermata.media.service.MediaSessionCallback;
import me.aap.fermata.ui.activity.CarSessions;
import me.aap.utils.log.Log;

/**
 * The projection based car app, shown by Android Auto in a part of the split screen.
 * <p>
 * Subclasses are shown as separate car apps, opening the UI with another initial screen, e.g.
 * YouTube. They share the connection to the media service.
 *
 * @author Andrey Pavlenko
 */
public class CarService extends CarActivityService {
	private static final long IDLE_TIMEOUT = 15000;
	private static final String EXTRA_MEDIA_CARD = "me.aap.fermata.auto.MEDIA_CARD";
	private static final int MEDIA_CARD_REQUEST = 0x4D43;
	private static final String MEDIA_CARD_ACTION = "MEDIA_SHOW_PLAYBACK_VIEW";
	private static int instances;

	@Override
	public Class<? extends CarActivity> getCarActivity() {
		return MainCarActivity.class;
	}

	@Override
	public void onCreate() {
		Log.d("Creating CarService: " + this);
		instances++;
		super.onCreate();
	}

	@Override
	public void onDestroy() {
		Log.d("Destroying CarService: " + this);
		// The connection is shared by all the projection based car apps
		if ((--instances == 0) && (MainCarActivity.service != null)) {
			FermataMediaServiceConnection s = MainCarActivity.service;
			MainCarActivity.service = null;
			MediaSessionCallback cb = s.getMediaSessionCallback();
			// Not, if a full screen app is open: it may be playing the shared session
			if ((cb != null) && cb.isPlaying() && !CarDisplay.get().isOpen()) cb.onPause();
			s.disconnect();
		}
		if (instances == 0) scheduleIdleCheck();
		super.onDestroy();
	}

	/**
	 * Tapping the media card in Android Auto opens the session activity of the media session.
	 * Android Auto maps it to a car app of the package and, with no exact match, it picks the first
	 * one it finds (e.g. the web browser). The media card must open the car app, shown last.
	 */
	static void setMediaCardTarget(@Nullable MediaSessionCallback cb, Class<?> carApp) {
		if (cb == null) return;
		Context ctx = FermataApplication.get();
		Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(ctx, carApp))
				.putExtra(EXTRA_MEDIA_CARD, true);
		cb.getSession().setSessionActivity(PendingIntent.getActivity(ctx, MEDIA_CARD_REQUEST, i,
				FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT));
	}

	/**
	 * Android Auto ignores the component of the session activity and opens the first car app of
	 * the package with the MEDIA_SHOW_PLAYBACK_VIEW action. Then the app continues the service,
	 * shown last.
	 */
	static boolean isMediaCardIntent(@Nullable Intent i) {
		if (i == null) return false;
		Log.i("Car app intent: ", i);
		// Android Auto opens the car app with its own action, not the session activity intent
		return MEDIA_CARD_ACTION.equals(i.getAction()) || i.getBooleanExtra(EXTRA_MEDIA_CARD, false);
	}

	/**
	 * When neither a projection based nor a full screen car app is running (the car has been
	 * disconnected), the sessions of the services are destroyed. The check is delayed, because,
	 * when switching between the car apps, one may be destroyed, before the other is created.
	 */
	static void scheduleIdleCheck() {
		FermataApplication.get().getHandler().postDelayed(() -> {
			if ((instances == 0) && !CarDisplay.get().isOpen()) {
				CarSessions.destroyAll();
				CarDisplay.get().releaseDisplay();
			}
		}, IDLE_TIMEOUT);
	}
}
