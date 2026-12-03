package me.aap.fermata.media.service;

import org.junit.Assert;
import org.junit.Test;

import me.aap.fermata.R;

public class ServiceArtTest extends Assert {

	@Test
	public void streamingServicesHaveTheirTileColor() {
		assertEquals(R.color.dc_youtube, ServiceArt.serviceColor(ServiceArt.YOUTUBE));
		assertEquals(R.color.dc_disney,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.disney.DisneyAddon"));
		assertEquals(R.color.dc_canal,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.canal.CanalPlusAddon"));
		assertEquals(R.color.dc_tvp,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.tvp.TvpVodAddon"));
		assertEquals(R.color.dc_player_pl,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.player.PlayerPlAddon"));
		assertEquals(R.color.dc_prime_video,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.prime.PrimeVideoAddon"));
	}

	@Test
	public void tvBrowserAndMyMedia() {
		assertEquals(R.color.dc_tv, ServiceArt.serviceColor(ServiceArt.TV));
		assertEquals(R.color.dc_web,
				ServiceArt.serviceColor("me.aap.fermata.addon.web.WebBrowserAddon"));
		assertEquals(R.color.dc_media, ServiceArt.serviceColor(ServiceArt.MY_MEDIA));
	}

	@Test
	public void otherAddons() {
		assertEquals(R.color.dc_other,
				ServiceArt.serviceColor("me.aap.fermata.addon.felex.FelexAddon"));
	}
}
