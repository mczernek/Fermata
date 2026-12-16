package me.aap.fermata.ui.activity;

import static android.content.res.Configuration.UI_MODE_NIGHT_NO;
import static android.content.res.Configuration.UI_MODE_NIGHT_UNDEFINED;
import static android.content.res.Configuration.UI_MODE_NIGHT_YES;
import static android.content.res.Configuration.UI_MODE_TYPE_CAR;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.appcompat.app.AppCompatDelegate;

import org.junit.Test;

public class NightModeTest {

	@Test
	public void autoThemesFollowTheSystem() {
		for (int t : new int[]{MainActivityPrefs.THEME_DASHCINEMA, MainActivityPrefs.THEME_SYSTEM}) {
			assertTrue(NightMode.isAuto(t));
			assertFalse(NightMode.isNight(t, UI_MODE_TYPE_CAR | UI_MODE_NIGHT_NO));
			assertTrue(NightMode.isNight(t, UI_MODE_TYPE_CAR | UI_MODE_NIGHT_YES));
			// Like the resources: the light colors are only used, when the night mode is "no"
			assertTrue(NightMode.isNight(t, UI_MODE_NIGHT_UNDEFINED));
			assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, NightMode.getAppCompatMode(t));
		}
	}

	@Test
	public void lightThemesAreNeverDark() {
		for (int t : new int[]{MainActivityPrefs.THEME_LIGHT, MainActivityPrefs.THEME_DASHCINEMA_LIGHT}) {
			assertFalse(NightMode.isAuto(t));
			assertFalse(NightMode.isNight(t, UI_MODE_NIGHT_YES));
			assertEquals(AppCompatDelegate.MODE_NIGHT_NO, NightMode.getAppCompatMode(t));
		}
	}

	@Test
	public void darkThemesAreNeverLight() {
		for (int t : new int[]{MainActivityPrefs.THEME_DARK, MainActivityPrefs.THEME_BLACK,
				MainActivityPrefs.THEME_STAR_WARS, MainActivityPrefs.THEME_PURPLE,
				MainActivityPrefs.THEME_CLASSIC, MainActivityPrefs.THEME_DASHCINEMA_DARK}) {
			assertFalse(NightMode.isAuto(t));
			assertTrue(NightMode.isNight(t, UI_MODE_NIGHT_NO));
			assertEquals(AppCompatDelegate.MODE_NIGHT_YES, NightMode.getAppCompatMode(t));
		}
	}

	@Test
	public void setNightKeepsTheType() {
		assertEquals(UI_MODE_TYPE_CAR | UI_MODE_NIGHT_YES,
				NightMode.setNight(UI_MODE_TYPE_CAR | UI_MODE_NIGHT_NO, true));
		assertEquals(UI_MODE_TYPE_CAR | UI_MODE_NIGHT_NO,
				NightMode.setNight(UI_MODE_TYPE_CAR | UI_MODE_NIGHT_YES, false));
	}

	@Test
	public void testScreensFilledByCallerAreNotRestorable() {
		assertFalse(NightMode.isRestorable(me.aap.utils.R.id.generic_dialog_fragment));
		assertFalse(NightMode.isRestorable(me.aap.utils.R.id.generic_fragment));
		assertFalse(NightMode.isRestorable(me.aap.utils.R.id.file_picker));
		assertTrue(NightMode.isRestorable(me.aap.fermata.R.id.car_home_fragment));
		assertTrue(NightMode.isRestorable(me.aap.fermata.R.id.settings_fragment));
	}
}
