package me.aap.fermata.media.service;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class ExclusivePlaybackTest extends Assert {

	@Before
	@After
	public void reset() {
		ExclusivePlayback.clear();
	}

	@Test
	public void startingOnePausesTheOthers() {
		TestPlayer tvp = new TestPlayer(null);
		TestPlayer yt = new TestPlayer(null);
		TestPlayer disney = new TestPlayer(null);
		ExclusivePlayback.register(tvp);
		ExclusivePlayback.register(yt);
		ExclusivePlayback.register(disney);

		ExclusivePlayback.started(yt);

		assertEquals(1, tvp.paused);
		assertEquals(0, yt.paused);
		assertEquals(1, disney.paused);
	}

	@Test
	public void ownEngineIsNotPaused() {
		Object ytEngine = new Object();
		TestPlayer ytPage = new TestPlayer(ytEngine);
		TestPlayer tvp = new TestPlayer(null);
		ExclusivePlayback.register(ytPage);
		ExclusivePlayback.register(tvp);

		// The media session reports its engine, playing the YouTube page
		ExclusivePlayback.started(ytEngine);

		assertEquals(0, ytPage.paused);
		assertEquals(1, tvp.paused);
	}

	@Test
	public void sessionPlayingThePageIsNotPaused() {
		Object ytEngine = new Object();
		TestPlayer ytPage = new TestPlayer(ytEngine);
		// The media session: the source is its own, if the source plays its engine
		TestPlayer session = new TestPlayer(null) {
			@Override
			public boolean isSource(Object source) {
				return super.isSource(source) ||
						((source instanceof ExclusivePlayback.Player p) && p.isSource(ytEngine));
			}
		};
		TestPlayer tvp = new TestPlayer(null);
		ExclusivePlayback.register(ytPage);
		ExclusivePlayback.register(session);
		ExclusivePlayback.register(tvp);

		ExclusivePlayback.started(ytPage);

		assertEquals(0, session.paused);
		assertEquals(1, tvp.paused);

		// Another page pauses the session
		ExclusivePlayback.started(tvp);
		assertEquals(1, session.paused);
		assertEquals(1, ytPage.paused);
	}

	@Test
	public void registeredOnce() {
		TestPlayer p = new TestPlayer(null);
		ExclusivePlayback.register(p);
		ExclusivePlayback.register(p);
		assertEquals(1, ExclusivePlayback.size());

		ExclusivePlayback.started(new Object());
		assertEquals(1, p.paused);
	}

	@Test
	public void unregisteredIsNotPaused() {
		TestPlayer a = new TestPlayer(null);
		TestPlayer b = new TestPlayer(null);
		ExclusivePlayback.register(a);
		ExclusivePlayback.register(b);
		ExclusivePlayback.unregister(a);

		ExclusivePlayback.started(new Object());

		assertEquals(0, a.paused);
		assertEquals(1, b.paused);
		assertEquals(1, ExclusivePlayback.size());
	}

	@Test
	public void pausedPlayerMayUnregister() {
		TestPlayer a = new TestPlayer(null) {
			@Override
			public void pause() {
				super.pause();
				ExclusivePlayback.unregister(this);
			}
		};
		TestPlayer b = new TestPlayer(null);
		ExclusivePlayback.register(a);
		ExclusivePlayback.register(b);

		ExclusivePlayback.started(new Object());

		assertEquals(1, a.paused);
		assertEquals(1, b.paused);
		assertEquals(1, ExclusivePlayback.size());
	}

	private static class TestPlayer implements ExclusivePlayback.Player {
		private final Object engine;
		int paused;

		TestPlayer(Object engine) {
			this.engine = engine;
		}

		@Override
		public void pause() {
			paused++;
		}

		@Override
		public boolean isSource(Object source) {
			return (source == this) || ((engine != null) && (source == engine));
		}
	}
}
