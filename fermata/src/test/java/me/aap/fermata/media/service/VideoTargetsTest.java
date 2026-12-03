package me.aap.fermata.media.service;

import org.junit.Assert;
import org.junit.Test;

public class VideoTargetsTest extends Assert {
	private static final int CAR = 0;
	private static final int PHONE = 1;

	@Test
	public void emptyHasNoView() {
		VideoTargets<String> t = new VideoTargets<>();
		assertTrue(t.isEmpty());
		assertNull(t.get());
	}

	@Test
	public void carBeforePhone() {
		VideoTargets<String> t = new VideoTargets<>();
		t.add("phone", PHONE);
		t.add("dash", CAR);
		assertEquals("dash", t.get());
	}

	@Test
	public void addedLastWinsWithoutPreference() {
		VideoTargets<String> t = new VideoTargets<>();
		t.add("fullScreen", CAR);
		t.add("dash", CAR);
		assertEquals("dash", t.get());
		assertFalse(t.add("fullScreen", CAR));
		assertEquals("dash", t.get());
	}

	@Test
	public void startedInDashCinemaWhileAnotherCarAppHasVideoView() {
		// The full screen app still shows the video of an earlier channel
		VideoTargets<String> t = new VideoTargets<>();
		t.add("fullScreen", CAR);
		// A channel is started in DashCinema, its surface is created afterwards
		t.prefer("dash");
		assertEquals("fullScreen", t.get());
		t.add("dash", CAR);
		assertEquals("dash", t.get());
		// The other car app creates its video view later: DashCinema keeps the video
		t.remove("fullScreen");
		t.add("fullScreen", CAR);
		assertEquals("dash", t.get());
	}

	@Test
	public void preferredGetsTheVideoBackWhenItsSurfaceIsRecreated() {
		VideoTargets<String> t = new VideoTargets<>();
		t.prefer("dash");
		t.add("dash", CAR);
		t.add("split", CAR);
		assertEquals("dash", t.get());
		assertTrue(t.remove("dash"));
		assertEquals("split", t.get());
		t.add("dash", CAR);
		assertEquals("dash", t.get());
	}

	@Test
	public void preferredPhoneDoesNotBeatTheCar() {
		VideoTargets<String> t = new VideoTargets<>();
		t.prefer("phone");
		t.add("phone", PHONE);
		t.add("dash", CAR);
		assertEquals("dash", t.get());
		t.remove("dash");
		assertEquals("phone", t.get());
	}

	@Test
	public void forgottenViewIsNotPreferred() {
		VideoTargets<String> t = new VideoTargets<>();
		t.add("dash", CAR);
		t.prefer("dash");
		t.add("split", CAR);
		assertEquals("dash", t.get());
		assertTrue(t.forget("dash"));
		assertNull(t.getPreferred());
		assertEquals("split", t.get());
		assertFalse(t.remove("dash"));
		assertTrue(t.remove("split"));
		assertTrue(t.isEmpty());
		assertNull(t.get());
	}
}
