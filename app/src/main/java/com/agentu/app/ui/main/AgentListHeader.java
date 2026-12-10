package com.agentu.app.ui.main;

import android.content.Context;
import android.util.AttributeSet;

import androidx.core.widget.NestedScrollView;

/** Keeps the results visible when filters need extra vertical space. */
public final class AgentListHeader extends NestedScrollView {
    public AgentListHeader(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // A wrap-content header keeps its natural size until it would crowd out the list.
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
            int limit = (int) (MeasureSpec.getSize(heightMeasureSpec) * 0.60f);
            heightMeasureSpec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
