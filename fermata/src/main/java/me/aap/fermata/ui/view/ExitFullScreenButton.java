package me.aap.fermata.ui.view;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static me.aap.utils.ui.UiUtils.toPx;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/**
 * The way back from the full screen video of a web site (YouTube, the other streaming sites and
 * the Web browser). There the navigation panel is not shown, the site's player gets all the
 * touches, and the player's own button that leaves the full screen is easy to miss. This pill
 * ("Exit full screen") is shown in the top start corner when the full screen starts and on every
 * touch, and hidden after a few seconds, like the player's own controls. Tap does the same as Back:
 * leaves the full screen, back to the page (e.g. the list of the videos).
 */
@SuppressLint("ViewConstructor")
public final class ExitFullScreenButton extends LinearLayout {
	static final long HIDE_DELAY = 4000;
	private static final long FADE_DURATION = 150;
	private final MainActivityDelegate activity;
	private final Runnable hide = this::hide;
	@Nullable
	private ObjectAnimator fade;

	public ExitFullScreenButton(MainActivityDelegate a) {
		super(a.getContext());
		activity = a;
		Context ctx = getContext();
		int cream = ContextCompat.getColor(ctx, R.color.dc_video_text);
		setId(R.id.exit_full_screen);
		setOrientation(HORIZONTAL);
		setGravity(Gravity.CENTER_VERTICAL);
		setElevation(toPx(ctx, 20));
		setMinimumHeight((int) toPx(ctx, 48));
		int padV = (int) toPx(ctx, 8);
		setPaddingRelative((int) toPx(ctx, 12), padV, (int) toPx(ctx, 18), padV);
		GradientDrawable bg = new GradientDrawable();
		// Over a video: dark in the light mode too
		bg.setColor(ContextCompat.getColor(ctx, R.color.dc_video_panel));
		bg.setStroke((int) toPx(ctx, 1), ContextCompat.getColor(ctx, R.color.dc_video_line));
		bg.setCornerRadius(toPx(ctx, 32));
		setBackground(bg);
		setForeground(ContextCompat.getDrawable(ctx,
				me.aap.utils.R.drawable.focusable_shape_transparent));
		setFocusable(true);
		setClickable(true);
		setContentDescription(ctx.getString(R.string.exit_full_screen));

		var icon = new AppCompatImageView(ctx);
		icon.setImageResource(R.drawable.nav_panel_back);
		icon.setImageTintList(ColorStateList.valueOf(cream));
		icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
		icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
		int iconSize = (int) toPx(ctx, 24);
		addView(icon, new LayoutParams(iconSize, iconSize));

		TextView text = new AppCompatTextView(ctx);
		text.setText(R.string.exit_full_screen);
		text.setTextColor(cream);
		text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
		text.setTypeface(ResourcesCompat.getFont(ctx, R.font.plus_jakarta_sans_extrabold));
		text.setSingleLine();
		text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
		var lp = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		lp.setMarginStart((int) toPx(ctx, 8));
		addView(text, lp);

		setOnClickListener(v -> {
			hide();
			// In the full screen, Back leaves it (WebBrowserFragment.onBackPressed())
			activity.onBackPressed();
		});

		var clp = new ConstraintLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		int margin = (int) toPx(ctx, 12);
		// Top start: the top end corner is Android Auto's Menu button in the full screen car apps,
		// the bottom is the player's seek bar and its buttons
		clp.startToStart = R.id.body_layout;
		clp.topToTop = R.id.body_layout;
		clp.setMarginStart(margin);
		clp.topMargin = margin;
		setLayoutParams(clp);
		setVisibility(GONE);
	}

	/**
	 * Shows the button over the full screen video of a web site and restarts the hide timer. Called
	 * on any user interaction and when the full screen starts. Elsewhere the button is hidden.
	 */
	public void show() {
		if (!activity.isSiteVideoMode()) {
			hide();
			return;
		}
		removeCallbacks(hide);
		postDelayed(hide, HIDE_DELAY);
		if ((getVisibility() == VISIBLE) && (fade == null)) return;
		if (getVisibility() != VISIBLE) {
			setAlpha(0f);
			setVisibility(VISIBLE);
		}
		fade(1f);
	}

	public void hide() {
		removeCallbacks(hide);
		if (getVisibility() != VISIBLE) return;
		if (hasFocus()) clearFocus();
		fade(0f);
	}

	private void fade(float alpha) {
		if (fade != null) fade.cancel();
		var a = ObjectAnimator.ofFloat(this, ALPHA, alpha).setDuration(FADE_DURATION);
		a.addListener(new AnimatorListenerAdapter() {
			private boolean canceled;

			@Override
			public void onAnimationCancel(Animator animation) {
				canceled = true;
			}

			@Override
			public void onAnimationEnd(Animator animation) {
				if (fade == animation) fade = null;
				if (!canceled && (alpha == 0f)) setVisibility(GONE);
			}
		});
		fade = a;
		a.start();
	}

	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
		removeCallbacks(hide);
		if (fade != null) fade.cancel();
	}
}
