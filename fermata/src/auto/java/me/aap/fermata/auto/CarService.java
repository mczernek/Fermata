package me.aap.fermata.auto;

import static android.app.PendingIntent.FLAG_IMMUTABLE;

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
		Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(ctx, carApp));
		cb.getSession().setSessionActivity(
				PendingIntent.getActivity(ctx, carApp.getName().hashCode(), i, FLAG_IMMUTABLE));
	}

	/**
	 * When neither a projection based nor a full screen car app is running (the car has been
	 * disconnected), the sessions of the services are destroyed. The check is delayed, because,
	 * when switching between the car apps, one may be destroyed, before the other is created.
	 */
	static void scheduleIdleCheck() {
		FermataApplication.get().getHandler().postDelayed(() -> {
			if ((instances == 0) && !CarDisplay.get().isOpen()) CarSessions.destroyAll();
		}, IDLE_TIMEOUT);
	}
}
