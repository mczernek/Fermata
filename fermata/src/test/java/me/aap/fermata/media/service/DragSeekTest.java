package me.aap.fermata.media.service;

import org.junit.Assert;
import org.junit.Test;

public class DragSeekTest extends Assert {
	private static final long MINUTE = 60_000;

	@Test
	public void dragOverTheWholeWidthMovesThroughTheWholeVideo() {
		DragSeek s = new DragSeek(1000);
		s.start(10 * MINUTE, 60 * MINUTE);
		// onScroll reports the distance to the left: negative, when the finger moves to the right
		s.scroll(-100);
		s.scroll(-150);
		assertEquals(25 * MINUTE, s.getPosition());

		s.scroll(300);
		assertEquals(7 * MINUTE, s.getPosition());
	}

	@Test
	public void staysWithinTheVideo() {
		DragSeek s = new DragSeek(1000);
		s.start(MINUTE, 10 * MINUTE);
		s.scroll(500);
		assertEquals(0, s.getPosition());
		s.scroll(-5000);
		assertEquals(10 * MINUTE, s.getPosition());
	}

	@Test
	public void movesMadeBeforeThePositionIsKnownCount() {
		DragSeek s = new DragSeek(800);
		s.scroll(-200);
		assertFalse(s.isReady());
		assertEquals(-1, s.getPosition());

		s.start(0, 8 * MINUTE);
		assertTrue(s.isReady());
		assertEquals(2 * MINUTE, s.getPosition());
	}

	@Test
	public void notReadyWithoutDuration() {
		DragSeek s = new DragSeek(800);
		s.start(0, 0);
		assertFalse(s.isReady());
		assertEquals(-1, s.getPosition());
	}

	@Test
	public void horizontalDragIsASeek() {
		assertTrue(DragSeek.isHorizontal(-30, 10));
		assertTrue(DragSeek.isHorizontal(30, -10));
		assertFalse(DragSeek.isHorizontal(10, 30));
		assertFalse(DragSeek.isHorizontal(0, 0));
	}
}
