package com.agentu.app.ui.home;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import com.agentu.app.R;

/** Caps the dashboard width without limiting its scrollable content height. */
public final class HomeScrollContent extends LinearLayout {
    private final int maxWidth;

    public HomeScrollContent(Context context, AttributeSet attrs) {
        super(context, attrs);
        maxWidth = getResources().getDimensionPixelSize(R.dimen.content_max);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int availableWidth = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? maxWidth : MeasureSpec.getSize(widthMeasureSpec);
        int contentWidth = Math.min(availableWidth, maxWidth);
        super.onMeasure(MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY), heightMeasureSpec);
    }
}
