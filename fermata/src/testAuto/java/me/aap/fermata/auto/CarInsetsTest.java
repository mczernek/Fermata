package me.aap.fermata.auto;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import me.aap.fermata.auto.CarInsets.Insets;

public class CarInsetsTest extends Assert {
	private static final int W = 1280;
	private static final int H = 720;
	private static final int PANEL = 100;
	// The action strip (Menu) and the map action strip (Pan)
	private static final int STRIP = 80;
	private final CarInsets insets = new CarInsets();

	@Before
	public void setUp() {
		insets.setSurface(W, H, 1f);
	}

	private void report(int left, int top, int right, int bottom) {
		insets.setVisibleArea(left, top, W - right, H - bottom);
	}

	private void assertContent(int left, int top, int right, int bottom) {
		assertEquals(new Insets(left, top, right, bottom), insets.getContentInsets());
	}

	private void assertVideo(int left, int top, int right, int bottom) {
		assertEquals(new Insets(left, top, right, bottom), insets.getVideoInsets());
	}

	@Test
	public void nothingIsCoveredWithoutThePanel() {
		assertContent(0, 0, 0, 0);
		report(0, STRIP, 0, 0);
		assertContent(0, 0, 0, 0);
		assertVideo(0, 0, 0, 0);
	}

	@Test
	public void panelOnTheLeft() {
		report(PANEL, STRIP, 0, 0);
		assertContent(PANEL, 0, 0, 0);
		assertVideo(PANEL, 0, PANEL, 0);
	}

	@Test
	public void panelOnTheRight() {
		report(0, STRIP, PANEL, 0);
		assertContent(0, 0, PANEL, 0);
		assertVideo(PANEL, 0, PANEL, 0);
	}

	@Test
	public void panelAtTheBottom() {
		report(0, STRIP, 0, PANEL);
		assertContent(0, 0, 0, PANEL);
		assertVideo(0, PANEL, 0, PANEL);
	}

	@Test
	public void panelAtTheTop() {
		// The size of the strip is estimated, until it's hidden
		report(0, PANEL + STRIP, 0, 0);
		assertContent(0, PANEL + STRIP - 72, 0, 0);
		report(0, PANEL, 0, 0);
		assertContent(0, PANEL, 0, 0);
		assertVideo(0, PANEL, 0, PANEL);
		report(0, PANEL + STRIP, 0, 0);
		assertContent(0, PANEL, 0, 0);
	}

	@Test
	public void panelAtTheTopAndAnotherEdgeChangedWhileTheButtonsAreHidden() {
		int pane = 450;
		for (int panel : new int[]{STRIP, PANEL}) {
			insets.setSurface(W, H, 2f);
			insets.setSurface(W, H, 1f);
			report(0, panel + STRIP, 0, 0);
			report(0, panel, 0, 0);
			report(pane, panel, 0, 0);
			assertContent(pane, panel, 0, 0);
			assertVideo(pane, panel, 0, panel);
			report(pane, panel + STRIP, 0, 0);
			assertContent(pane, panel, 0, 0);
			report(0, panel, 0, 0);
			assertContent(0, panel, 0, 0);
			report(0, panel, 0, 50);
			assertContent(0, panel, 0, 50);
			assertVideo(0, panel, 0, panel);
		}
	}

	@Test
	public void panelAtTheTopAndAnotherEdgeChangedWhileTheButtonsAreShown() {
		int pane = 450;
		report(0, STRIP + STRIP, 0, 0);
		report(0, STRIP, 0, 0);
		report(pane, STRIP + STRIP, 0, 0);
		assertContent(pane, STRIP, 0, 0);
		// Closed together with hiding the buttons
		report(0, STRIP, 0, 0);
		assertContent(0, STRIP, 0, 0);
	}

	@Test
	public void panelMovedFromTheTopIsReplacedByTheButtons() {
		report(0, STRIP + STRIP, 0, 0);
		report(0, STRIP, 0, 0);
		// The strip is as high as the panel was
		report(PANEL, STRIP, 0, 0);
		report(PANEL, 0, 0, 0);
		assertContent(PANEL, 0, 0, 0);
		report(PANEL, STRIP, 0, 0);
		assertContent(PANEL, 0, 0, 0);
	}

	@Test
	public void contentDoesNotMoveWhenTheButtonsAreShownAndHidden() {
		report(PANEL, STRIP, STRIP, 0);
		report(PANEL, 0, 0, 0);
		assertContent(PANEL, 0, 0, 0);
		report(PANEL, STRIP, STRIP, 0);
		assertContent(PANEL, 0, 0, 0);
		report(PANEL, 0, 0, 0);
		assertContent(PANEL, 0, 0, 0);
	}

	@Test
	public void panelMovedToAnotherEdge() {
		report(PANEL, STRIP, 0, 0);
		report(PANEL, 0, 0, 0);
		report(0, STRIP, PANEL, 0);
		assertContent(0, 0, PANEL, 0);
		report(0, 0, PANEL, 0);
		report(0, STRIP, 0, PANEL);
		assertContent(0, 0, 0, PANEL);
	}

	@Test
	public void splitScreenPane() {
		int pane = 450;
		report(PANEL, 0, 0, 0);
		// Opened and closed, while the action strip is shown
		report(PANEL, STRIP, pane, 0);
		assertContent(PANEL, 0, pane, 0);
		// The video is centered next to the pane
		assertVideo(PANEL, 0, pane, 0);
		report(PANEL, 0, pane, 0);
		assertContent(PANEL, 0, pane, 0);
		report(PANEL, STRIP, 0, 0);
		assertContent(PANEL, 0, 0, 0);
		assertVideo(PANEL, 0, PANEL, 0);
	}

	@Test
	public void insetsAreKeptUntilTheAreaOfTheNewSurfaceIsReported() {
		report(PANEL, 0, 0, 0);
		insets.setSurface(800, 480, 1f);
		assertContent(PANEL, 0, 0, 0);
		insets.setVisibleArea(0, 0, 800, 400);
		assertContent(0, 0, 0, 80);
	}

	@Test
	public void emptyAreaIsIgnored() {
		report(PANEL, 0, 0, 0);
		insets.setVisibleArea(0, 0, 0, 0);
		assertContent(PANEL, 0, 0, 0);
	}
}
