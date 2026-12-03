package me.aap.fermata.media.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.HashMap;
import java.util.Map;

import me.aap.fermata.R;
import me.aap.fermata.addon.AddonInfo;
import me.aap.fermata.addon.FermataAddon;
import me.aap.utils.log.Log;

/**
 * The artwork of the media session, shown by Android Auto on its media card (the big tile and
 * the small widget under the app) and in the notification: the service, that is playing, in its
 * DashCinema color with its dark icon, like its tile on the home screen (see docs/design.md).
 */
public final class ServiceArt {
	public static final String TV = "me.aap.fermata.addon.tv.TvAddon";
	public static final String YOUTUBE = "me.aap.fermata.addon.web.yt.YoutubeAddon";
	/**
	 * Not an addon: the local media (Folders, Favorites, Playlists).
	 */
	public static final String MY_MEDIA = "my_media";
	static final int SIZE = 320;
	private static final Map<String, Bitmap> cache = new HashMap<>();

	private ServiceArt() {
	}

	/**
	 * The color of the service: its home tile, its media card.
	 *
	 * @param service the class name of the addon or {@link #MY_MEDIA}
	 */
	@ColorRes
	public static int serviceColor(String service) {
		if (service.equals(MY_MEDIA)) return R.color.dc_media;
		if (service.equals(TV)) return R.color.dc_tv;
		if (service.endsWith(".YoutubeAddon")) return R.color.dc_youtube;
		if (service.endsWith(".DisneyAddon")) return R.color.dc_disney;
		if (service.endsWith(".CanalPlusAddon")) return R.color.dc_canal;
		if (service.endsWith(".TvpVodAddon")) return R.color.dc_tvp;
		if (service.endsWith(".PlayerPlAddon")) return R.color.dc_player_pl;
		if (service.endsWith(".PrimeVideoAddon")) return R.color.dc_prime_video;
		if (service.endsWith(".WebBrowserAddon")) return R.color.dc_web;
		return R.color.dc_other;
	}

	/**
	 * @param service the class name of the addon or {@link #MY_MEDIA}
	 * @return the artwork of the service: its color with its icon in the middle
	 */
	@Nullable
	public static synchronized Bitmap get(Context ctx, String service) {
		Bitmap bm = cache.get(service);
		if (bm != null) return bm;
		bm = draw(ctx, service, null);
		if (bm != null) cache.put(service, bm);
		return bm;
	}

	/**
	 * @param logo the logo of what's playing, e.g. a TV channel
	 * @return the color of the service with the logo in the middle, on a dark rounded box (like the
	 * channel cards), or {@link #get(Context, String)}, if there is no logo
	 */
	@Nullable
	public static Bitmap withLogo(Context ctx, String service, @Nullable Bitmap logo) {
		if ((logo == null) || (logo.getWidth() <= 0) || (logo.getHeight() <= 0)) {
			return get(ctx, service);
		}
		Bitmap bm = draw(ctx, service, logo);
		return (bm != null) ? bm : get(ctx, service);
	}

	@Nullable
	private static Bitmap draw(Context ctx, String service, @Nullable Bitmap logo) {
		try {
			Bitmap bm = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
			Canvas c = new Canvas(bm);
			c.drawColor(ContextCompat.getColor(ctx, serviceColor(service)));

			if (logo == null) {
				Drawable d = ContextCompat.getDrawable(ctx, icon(service));
				if (d == null) return bm;
				d = d.mutate();
				d.setTint(ContextCompat.getColor(ctx, R.color.dc_on_tile));
				// Centered: Android Auto crops the artwork and writes the title over its bottom
				int size = SIZE * 44 / 100;
				int off = (SIZE - size) / 2;
				d.setBounds(off, off, off + size, off + size);
				d.draw(c);
			} else {
				float box = SIZE * 0.62f;
				float off = (SIZE - box) / 2;
				Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
				p.setColor(ContextCompat.getColor(ctx, R.color.dc_surface_high));
				c.drawRoundRect(new RectF(off, off, off + box, off + box), box * 0.27f, box * 0.27f, p);
				float max = box * 0.78f;
				float scale = Math.min(max / logo.getWidth(), max / logo.getHeight());
				float w = logo.getWidth() * scale;
				float h = logo.getHeight() * scale;
				float l = (SIZE - w) / 2;
				float t = (SIZE - h) / 2;
				p.setFilterBitmap(true);
				c.drawBitmap(logo, null, new RectF(l, t, l + w, t + h), p);
			}

			return bm;
		} catch (Exception err) {
			Log.e(err, "Failed to draw the artwork of ", service);
			return null;
		}
	}

	@DrawableRes
	private static int icon(String service) {
		if (service.equals(MY_MEDIA)) return me.aap.utils.R.drawable.folder;
		try {
			AddonInfo ai = FermataAddon.findAddonInfo(service);
			return ai.icon;
		} catch (RuntimeException err) {
			return R.drawable.notification;
		}
	}
}
