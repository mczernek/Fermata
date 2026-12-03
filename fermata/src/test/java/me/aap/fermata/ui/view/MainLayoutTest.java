package me.aap.fermata.ui.view;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;

import org.junit.Assert;
import org.junit.Test;

public class MainLayoutTest extends Assert {

	@Test
	public void hiddenOverlayAppearsOnTouchDownOnly() {
		assertTrue(MainLayout.showsOverlay(true, ACTION_DOWN));
		assertFalse(MainLayout.showsOverlay(true, ACTION_MOVE));
		assertFalse(MainLayout.showsOverlay(true, ACTION_UP));
		assertFalse(MainLayout.showsOverlay(true, ACTION_CANCEL));
	}

	@Test
	public void visibleOverlayStaysOnAnyTouch() {
		assertTrue(MainLayout.showsOverlay(false, ACTION_DOWN));
		assertTrue(MainLayout.showsOverlay(false, ACTION_MOVE));
		assertTrue(MainLayout.showsOverlay(false, ACTION_UP));
	}
}
