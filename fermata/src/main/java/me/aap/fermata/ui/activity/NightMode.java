package me.aap.fermata.ui.activity;

import static android.content.res.Configuration.UI_MODE_NIGHT_MASK;
import static android.content.res.Configuration.UI_MODE_NIGHT_NO;
import static android.content.res.Configuration.UI_MODE_NIGHT_UNDEFINED;
import static android.content.res.Configuration.UI_MODE_NIGHT_YES;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * The light and dark mode of the themes.
 * <p>
 * The DashCinema colors have light variants (values-notnight), selected by the night mode of the
 * context. A theme is either always light, always dark or follows the system: the phone or, in the
 * car, Android Auto.
 */
public final class NightMode {

	private NightMode() {
	}

	/**
	 * Whether the theme follows the light or dark mode of the system.
	 */
	public static boolean isAuto(int theme) {
		return (theme == MainActivityPrefs.THEME_DASHCINEMA) ||
				(theme == MainActivityPrefs.THEME_SYSTEM);
	}

	/**
	 * @param uiMode the {@link android.content.res.Configuration#uiMode} of the system
	 * @return whether the theme is shown in the dark mode
	 */
	public static boolean isNight(int theme, int uiMode) {
		if (isAuto(theme)) return (uiMode & UI_MODE_NIGHT_MASK) != UI_MODE_NIGHT_NO;
		return (theme != MainActivityPrefs.THEME_LIGHT) &&
				(theme != MainActivityPrefs.THEME_DASHCINEMA_LIGHT);
	}

	/**
	 * Replaces the night mode of the {@link android.content.res.Configuration#uiMode}.
	 */
	public static int setNight(int uiMode, boolean night) {
		return (uiMode & ~UI_MODE_NIGHT_MASK) | (night ? UI_MODE_NIGHT_YES : UI_MODE_NIGHT_NO);
	}

	/**
	 * The {@link AppCompatDelegate#setLocalNightMode(int)} of the activities.
	 */
	public static int getAppCompatMode(int theme) {
		if (isAuto(theme)) return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
		return isNight(theme, UI_MODE_NIGHT_UNDEFINED) ? AppCompatDelegate.MODE_NIGHT_YES :
				AppCompatDelegate.MODE_NIGHT_NO;
	}
}
