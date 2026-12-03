package me.aap.fermata.ui.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;

import me.aap.fermata.R;

/**
 * The root layout of the main activity. Every touch and key event shows the {@link NavPanel}, or
 * over the full screen video of a web site, the {@link ExitFullScreenButton}.
 */
public class MainLayout extends ConstraintLayout {

	public MainLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
		super(context, attrs);
	}

	@Override
	public boolean dispatchTouchEvent(MotionEvent e) {
		ExitFullScreenButton exit = findViewById(R.id.exit_full_screen);
		NavPanel p = findViewById(R.id.nav_panel);
		if ((p != null) && p.interceptParentTouch(e)) return true;
		// The tap, that shows the hidden panel or button, must not click it: it goes to the content
		boolean exitHidden = (exit != null) && (exit.getVisibility() != VISIBLE);
		boolean panelHidden = (p != null) && (p.getVisibility() != VISIBLE);
		boolean handled = super.dispatchTouchEvent(e);
		int action = e.getActionMasked();
		if ((exit != null) && showsOverlay(exitHidden, action)) exit.show();
		if ((p != null) && showsOverlay(panelHidden, action)) p.show();
		return handled;
	}

	/**
	 * Whether a touch event (after it has been dispatched) shows the overlay (the navigation panel or
	 * the exit full screen button), or restarts its hide timer. A hidden overlay appears on the touch
	 * down only, so the rest of the gesture is not dispatched to it.
	 */
	static boolean showsOverlay(boolean hidden, int action) {
		return !hidden || (action == MotionEvent.ACTION_DOWN);
	}

	@Override
	public boolean dispatchKeyEvent(KeyEvent e) {
		if (e.getAction() == KeyEvent.ACTION_DOWN) {
			ExitFullScreenButton exit = findViewById(R.id.exit_full_screen);
			if (exit != null) exit.show();
			NavPanel p = findViewById(R.id.nav_panel);
			if (p != null) p.show();
		}
		return super.dispatchKeyEvent(e);
	}

	@Override
	public boolean dispatchGenericMotionEvent(MotionEvent e) {
		ExitFullScreenButton exit = findViewById(R.id.exit_full_screen);
		if (exit != null) exit.show();
		NavPanel p = findViewById(R.id.nav_panel);
		if (p != null) p.show();
		return super.dispatchGenericMotionEvent(e);
	}
}
