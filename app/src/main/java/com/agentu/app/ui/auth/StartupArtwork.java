package com.agentu.app.ui.auth;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.core.content.ContextCompat;

import com.agentu.app.R;

public final class StartupArtwork extends View {
    // The reference uses a 328 by 692 canvas inside the phone frame.
    private static final float ART_WIDTH = 328f;
    private static final float ART_HEIGHT = 692f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable art;
    private final Drawable corners;
    private final Typeface bold = Typeface.create("sans-serif-black", Typeface.NORMAL);
    private final ValueAnimator loading = ValueAnimator.ofFloat(0f, 34f);
    private final int lime;
    private final int white;
    private final int caption;
    private final int track;
    private final String name;
    private final String tagline;
    private final String motto;
    private float offset;

    public StartupArtwork(Context context, AttributeSet attrs) {
        super(context, attrs);
        art = ContextCompat.getDrawable(context, R.drawable.splash_art);
        corners = ContextCompat.getDrawable(context, R.drawable.splash_corners);
        art.setBounds(0, 0, (int) ART_WIDTH, (int) ART_HEIGHT);
        lime = ContextCompat.getColor(context, R.color.splash_lime);
        white = ContextCompat.getColor(context, R.color.splash_wordmark);
        caption = ContextCompat.getColor(context, R.color.splash_caption);
        track = ContextCompat.getColor(context, R.color.splash_track);
        name = context.getString(R.string.splash_name);
        tagline = context.getString(R.string.tagline);
        motto = context.getString(R.string.splash_motto);
        loading.setDuration(720);
        loading.setInterpolator(new AccelerateDecelerateInterpolator());
        loading.setRepeatCount(ValueAnimator.INFINITE);
        loading.setRepeatMode(ValueAnimator.REVERSE);
        loading.addUpdateListener(animation -> {
            offset = (float) animation.getAnimatedValue();
            invalidate();
        });
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (ValueAnimator.areAnimatorsEnabled()) {
            loading.start();
        }
    }

    @Override protected void onDetachedFromWindow() {
        loading.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        corners.setBounds(0, 0, width, height);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        corners.draw(canvas);
        float scale = Math.min(getWidth() / ART_WIDTH, getHeight() / ART_HEIGHT);
        canvas.save();
        canvas.translate((getWidth() - ART_WIDTH * scale) / 2f, (getHeight() - ART_HEIGHT * scale) / 2f);
        canvas.scale(scale, scale);
        art.draw(canvas);

        paint.setTypeface(bold);
        paint.setTextSize(55);
        paint.setTextScaleX(.96f);
        float nameX = (ART_WIDTH - paint.measureText(name) - 8f) / 2f;
        paint.setColor(white);
        canvas.drawText(name, nameX, 390, paint);
        paint.setColor(lime);
        canvas.drawRoundRect(243, 382, 254, 391, 4.5f, 4.5f, paint);

        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextScaleX(1);
        paint.setTextSize(12.5f);
        paint.setColor(white);
        canvas.drawText(tagline, (ART_WIDTH - paint.measureText(tagline)) / 2f, 419, paint);

        paint.setColor(track);
        canvas.drawRoundRect(134, 606, 194, 610.5f, 2.25f, 2.25f, paint);
        paint.setColor(lime);
        canvas.drawRoundRect(134 + offset, 606, 159 + offset, 610.5f, 2.25f, 2.25f, paint);
        paint.setColor(caption);
        paint.setTextSize(9);
        float spacing = 1.65f;
        float left = (ART_WIDTH - paint.measureText(motto) - spacing * (motto.length() - 1)) / 2f;
        for (int i = 0; i < motto.length(); i++) {
            canvas.drawText(motto, i, i + 1, left, 635, paint);
            left += paint.measureText(motto, i, i + 1) + spacing;
        }
        canvas.restore();
    }
}
