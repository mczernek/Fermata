package me.aap.fermata.auto;

import static android.os.SystemClock.uptimeMillis;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.media.ImageReader;

import androidx.car.app.SurfaceContainer;

import java.io.File;
import java.io.FileOutputStream;

import me.aap.fermata.FermataApplication;
import me.aap.utils.log.Log;

/**
 * Debug only. Emulates the car surface of the mirror apps ({@link MirrorServiceFS}) without
 * Android Auto: the phone screen is mirrored into an offscreen ImageReader, like the car surface,
 * while the app stays in the background, as it is when Android Auto binds it.
 * <p>
 * adb shell am broadcast -n <package>/me.aap.fermata.auto.MirrorPreviewReceiver --es cmd start \
 * [--ei w 1920 --ei h 720 --ei dpi 200]
 * <br>--es cmd tap --ef x 100 --ef y 100 (car surface coordinates)
 * <br>--es cmd scroll --ef x -300 --ef y 0 (distance, like SurfaceCallback.onScroll)
 * <br>--es cmd snap (saves the last mirrored frame to files/mirror.png)
 * <br>--es cmd stop
 */
public class MirrorPreviewReceiver extends BroadcastReceiver {
	private static MirrorDisplay md;
	private static ImageReader reader;
	private static SurfaceContainer sc;
	private static Bitmap last;

	@Override
	public void onReceive(Context ctx, Intent intent) {
		var cmd = intent.getStringExtra("cmd");
		Log.i("MirrorPreview: ", cmd);
		if (cmd == null) return;
		switch (cmd) {
			case "start" -> start(intent);
			case "tap" -> {
				if (md != null) md.tap(intent.getFloatExtra("x", 0), intent.getFloatExtra("y", 0));
			}
			case "scroll" -> scroll(intent.getFloatExtra("x", 0), intent.getFloatExtra("y", 0));
			case "snap" -> snap(ctx);
			case "stop" -> stop();
		}
	}

	private static void start(Intent intent) {
		stop();
		var w = intent.getIntExtra("w", 1920);
		var h = intent.getIntExtra("h", 720);
		var dpi = intent.getIntExtra("dpi", 200);
		reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
		reader.setOnImageAvailableListener(r -> {
			try (var img = r.acquireLatestImage()) {
				if (img == null) return;
				var p = img.getPlanes()[0];
				var pad = (p.getRowStride() - p.getPixelStride() * w) / p.getPixelStride();
				var b = Bitmap.createBitmap(w + pad, h, Bitmap.Config.ARGB_8888);
				b.copyPixelsFromBuffer(p.getBuffer());
				last = Bitmap.createBitmap(b, 0, 0, w, h);
			} catch (Exception err) {
				Log.e(err, "MirrorPreview: failed to read frame");
			}
		}, FermataApplication.get().getHandler());
		sc = new SurfaceContainer(reader.getSurface(), w, h, dpi);
		md = MirrorDisplay.get();
		md.setSurface(sc);
	}

	private static void scroll(float dx, float dy) {
		if (md == null) return;
		// Like MirrorServiceFS.onScroll: down in the center, move by the distance, up
		var time = uptimeMillis();
		var x = sc.getWidth() / 2f;
		var y = sc.getHeight() / 2f;
		if (!md.motionEvent(time, time, ACTION_DOWN, x, y)) {
			Log.i("MirrorPreview: scroll not dispatched");
			return;
		}
		for (int i = 1; i <= 5; i++) {
			md.motionEvent(time, time + i * 20L, ACTION_MOVE, x - dx * i / 5f, y - dy * i / 5f);
		}
		md.motionEvent(time, time + 120L, ACTION_UP, x - dx, y - dy);
	}

	private static void snap(Context ctx) {
		var b = last;
		if (b == null) {
			Log.i("MirrorPreview: no frame");
			return;
		}
		var f = new File(ctx.getFilesDir(), "mirror.png");
		try (var out = new FileOutputStream(f)) {
			b.compress(Bitmap.CompressFormat.PNG, 100, out);
			Log.i("MirrorPreview: saved ", f);
		} catch (Exception err) {
			Log.e(err, "MirrorPreview: failed to save frame");
		}
	}

	private static void stop() {
		if (md != null) {
			if (sc != null) md.releaseSurface(sc);
			md.release();
			md = null;
		}
		if (reader != null) {
			reader.close();
			reader = null;
		}
		sc = null;
		last = null;
	}
}
