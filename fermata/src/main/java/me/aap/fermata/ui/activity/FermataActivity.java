package me.aap.fermata.ui.activity;

import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;

import me.aap.utils.ui.activity.AppActivity;

/**
 * @author Andrey Pavlenko
 */
public interface FermataActivity extends AppActivity {

	boolean isCarActivity();

	/**
	 * The fragment to show on start (e.g. YouTube), instead of the default one, or 0.
	 */
	@IdRes
	default int getInitialFragmentId() {
		return 0;
	}

	/**
	 * The home screen with tiles is always used, regardless of the preference. E.g. the full screen
	 * car apps have no navigation bar, so the home screen is the only way to all the options.
	 */
	default boolean isCarHomeRequired() {
		return false;
	}

	/**
	 * Whether the touch position of the drag events is delivered. It's not in the full screen car
	 * apps, that only receive the scroll distances.
	 */
	default boolean isTouchDragSupported() {
		return true;
	}

	/**
	 * The width (dp) of the top end corner, covered by the system UI, e.g. the action strip of the
	 * full screen car apps. The screen headers leave it free.
	 */
	default int getTopEndInsetDp() {
		return 0;
	}

	void setRequestedOrientation(int requestedOrientation);

	@Nullable
	default EditText startInput(TextWatcher w) {
		return null;
	}

	default void stopInput() {
	}

	default boolean isInputActive() {
		return false;
	}

	/**
	 * The UI is covered by a hint, because another car app is shown. It must not be created again
	 * now: it would take the web page from that app.
	 */
	default boolean isSuspended() {
		return false;
	}

	/**
	 * The activity is not in the foreground. It must not be created again now: its state may have been
	 * already saved and the current screen would be lost.
	 */
	default boolean isInBackground() {
		return false;
	}

	default boolean setTextInput(String text) {
		return false;
	}
}
