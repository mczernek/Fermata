package me.aap.fermata.ui.view;

import org.junit.Assert;
import org.junit.Test;

public class ControlPanelViewTest extends Assert {
	private static final byte NONE = 0;
	private static final byte PLAYING = 1;
	private static final byte PLAYING_VIDEO = 3;

	@Test
	public void shownWhilePlayingOutsideTheWebPages() {
		assertTrue(ControlPanelView.isShownOutsideVideoMode(PLAYING, false));
		assertTrue(ControlPanelView.isShownOutsideVideoMode(PLAYING_VIDEO, false));
	}

	@Test
	public void hiddenOnTheWebPages() {
		assertFalse(ControlPanelView.isShownOutsideVideoMode(PLAYING, true));
		assertFalse(ControlPanelView.isShownOutsideVideoMode(PLAYING_VIDEO, true));
	}

	@Test
	public void hiddenWhenNothingPlays() {
		assertFalse(ControlPanelView.isShownOutsideVideoMode(NONE, false));
		assertFalse(ControlPanelView.isShownOutsideVideoMode(NONE, true));
	}

	@Test
	public void noFragmentDoesNotHide() {
		assertFalse(ControlPanelView.isHiddenBy(null));
	}
}
