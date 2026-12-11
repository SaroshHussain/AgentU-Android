package com.agentu.app.utils;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.ActionMode;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.PointerIcon;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import com.agentu.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Adds mouse-only feedback without consuming input or replacing backgrounds and ripples. */
public final class MouseHoverFeedback implements Window.Callback {
    private static final long DURATION_MS = 135;
    private static final float LIGHTEN = 0.09f;
    private final Window window;
    private final Window.Callback delegate;
    private final Map<View, Highlight> highlights = new HashMap<>();
    private final ViewTreeObserver.OnPreDrawListener preDraw = this::refreshTarget;
    private View decor;
    private View target;
    private PointerIcon previousPointer;
    private float x;
    private float y;

    private MouseHoverFeedback(Window window, Window.Callback callback) {
        this.window = window;
        delegate = callback;
    }

    public static void install(Window window) {
        Window.Callback callback = window.getCallback();
        if (callback != null && !(callback instanceof MouseHoverFeedback)) {
            window.setCallback(new MouseHoverFeedback(window, callback));
        }
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_HOVER_ENTER:
                case MotionEvent.ACTION_HOVER_MOVE:
                    x = event.getX();
                    y = event.getY();
                    if (decor == null) {
                        decor = window.getDecorView();
                        decor.getViewTreeObserver().addOnPreDrawListener(preDraw);
                    }
                    refreshTarget();
                    break;
                case MotionEvent.ACTION_HOVER_EXIT:
                    stopTracking(false);
                    break;
            }
        }
        return delegate.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER) {
            stopTracking(true);
        }
        return delegate.dispatchTouchEvent(event);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        if (!hasFocus) {
            stopTracking(true);
        }
        delegate.onWindowFocusChanged(hasFocus);
    }

    @Override
    public void onDetachedFromWindow() {
        stopTracking(true);
        delegate.onDetachedFromWindow();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) { return delegate.dispatchKeyEvent(event); }
    @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) { return delegate.dispatchKeyShortcutEvent(event); }
    @Override public boolean dispatchTrackballEvent(MotionEvent event) { return delegate.dispatchTrackballEvent(event); }
    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) { return delegate.dispatchPopulateAccessibilityEvent(event); }
    @Override public View onCreatePanelView(int feature) { return delegate.onCreatePanelView(feature); }
    @Override public boolean onCreatePanelMenu(int feature, Menu menu) { return delegate.onCreatePanelMenu(feature, menu); }
    @Override public boolean onPreparePanel(int feature, View view, Menu menu) { return delegate.onPreparePanel(feature, view, menu); }
    @Override public boolean onMenuOpened(int feature, Menu menu) { return delegate.onMenuOpened(feature, menu); }
    @Override public boolean onMenuItemSelected(int feature, MenuItem item) { return delegate.onMenuItemSelected(feature, item); }
    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams attrs) { delegate.onWindowAttributesChanged(attrs); }
    @Override public void onContentChanged() { delegate.onContentChanged(); }
    @Override public void onAttachedToWindow() { delegate.onAttachedToWindow(); }
    @Override public void onPanelClosed(int feature, Menu menu) { delegate.onPanelClosed(feature, menu); }
    @Override public boolean onSearchRequested() { return delegate.onSearchRequested(); }
    @Override public boolean onSearchRequested(SearchEvent event) { return delegate.onSearchRequested(event); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) { return delegate.onWindowStartingActionMode(callback); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return delegate.onWindowStartingActionMode(callback, type); }
    @Override public void onActionModeStarted(ActionMode mode) { delegate.onActionModeStarted(mode); }
    @Override public void onActionModeFinished(ActionMode mode) { delegate.onActionModeFinished(mode); }
    @Override public void onProvideKeyboardShortcuts(List<KeyboardShortcutGroup> groups, Menu menu, int deviceId) {
        delegate.onProvideKeyboardShortcuts(groups, menu, deviceId);
    }
    @Override public void onPointerCaptureChanged(boolean captured) { delegate.onPointerCaptureChanged(captured); }

    private boolean refreshTarget() {
        if (decor != null) {
            setTarget(findTarget(decor, x, y), false);
        }
        return true;
    }

    private void stopTracking(boolean immediately) {
        if (decor != null) {
            decor.getViewTreeObserver().removeOnPreDrawListener(preDraw);
            decor = null;
        }
        setTarget(null, immediately);
        if (immediately) {
            for (Highlight highlight : new ArrayList<>(highlights.values())) {
                highlight.clear();
            }
        }
    }

    private void setTarget(View next, boolean immediately) {
        if (target == next) {
            return;
        }
        if (target != null) {
            target.setPointerIcon(previousPointer);
            Highlight old = highlights.get(target);
            if (old != null) {
                if (immediately || !target.isEnabled() || !target.isShown() || !target.isAttachedToWindow()) {
                    old.clear();
                } else {
                    old.animateTo(0f);
                }
            }
        }
        target = next;
        previousPointer = null;
        if (next != null) {
            previousPointer = next.getPointerIcon();
            next.setPointerIcon(PointerIcon.getSystemIcon(next.getContext(), PointerIcon.TYPE_HAND));
            Highlight highlight = highlights.get(next);
            if (highlight == null) {
                highlight = new Highlight(next);
                highlights.put(next, highlight);
            }
            highlight.animateTo(1f);
        }
    }

    private static View findTarget(View view, float x, float y) {
        if (view.getVisibility() != View.VISIBLE || !view.isEnabled() || view.getAlpha() == 0f
                || x < 0 || y < 0 || x >= view.getWidth() || y >= view.getHeight()) {
            return null;
        }
        if (view instanceof EditText) {
            return null; // Preserve the text cursor and editing behavior.
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            View best = null;
            float highestZ = Float.NEGATIVE_INFINITY;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                if (child.getZ() <= highestZ) {
                    continue;
                }
                float[] point = {x + group.getScrollX() - child.getLeft(),
                        y + group.getScrollY() - child.getTop()};
                if (!child.getMatrix().isIdentity()) {
                    Matrix inverse = new Matrix();
                    if (!child.getMatrix().invert(inverse)) {
                        continue;
                    }
                    inverse.mapPoints(point);
                }
                View found = findTarget(child, point[0], point[1]);
                if (found != null) {
                    best = found;
                    highestZ = child.getZ();
                }
            }
            if (best != null) {
                return best;
            }
        }
        return view.isClickable() || view.isLongClickable() || view instanceof Spinner ? view : null;
    }

    private final class Highlight implements View.OnAttachStateChangeListener {
        private final View view;
        private final ColorStateList originalFill;
        private final Consumer<ColorStateList> setFill;
        private final HoverScrim scrim;
        private ValueAnimator animator;
        private float progress;

        Highlight(View view) {
            this.view = view;
            ColorStateList fill = null;
            Consumer<ColorStateList> setter = null;
            if (view instanceof MaterialCardView) {
                MaterialCardView card = (MaterialCardView) view;
                fill = card.getCardBackgroundColor();
                setter = card::setCardBackgroundColor;
            } else if (view instanceof MaterialButton) {
                MaterialButton button = (MaterialButton) view;
                fill = button.getBackgroundTintList();
                setter = button::setBackgroundTintList;
            }
            // Use the component's fill when it has one. Transparent controls need a hover surface.
            if (fill != null && Color.alpha(fill.getColorForState(view.getDrawableState(), fill.getDefaultColor())) != 0) {
                originalFill = fill;
                setFill = setter;
                scrim = null;
            } else {
                originalFill = null;
                setFill = null;
                scrim = new HoverScrim(view);
                view.getOverlay().add(scrim);
            }
            view.addOnAttachStateChangeListener(this);
        }

        void animateTo(float end) {
            cancelAnimation();
            animator = ValueAnimator.ofFloat(progress, end);
            animator.setDuration(DURATION_MS);
            animator.addUpdateListener(value -> apply((float) value.getAnimatedValue()));
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator finished) {
                    if (animator == finished && end == 0f) {
                        animator = null;
                        clear();
                    }
                }
            });
            animator.start();
        }

        private void apply(float amount) {
            progress = amount;
            if (setFill != null) {
                int original = originalFill.getColorForState(view.getDrawableState(), originalFill.getDefaultColor());
                boolean lightSurface = ColorUtils.calculateLuminance(original) > 0.94;
                int hoverColor = lightSurface ? ContextCompat.getColor(view.getContext(), R.color.home_sage) : Color.WHITE;
                float strength = lightSurface ? 0.24f : LIGHTEN;
                int blended = ColorUtils.blendARGB(original, hoverColor, strength * amount);
                setFill.accept(ColorStateList.valueOf(ColorUtils.setAlphaComponent(blended, Color.alpha(original))));
            } else {
                scrim.setBounds(0, 0, view.getWidth(), view.getHeight());
                scrim.setAlpha(Math.round(255 * 0.20f * amount));
            }
        }

        private void cancelAnimation() {
            if (animator != null) {
                ValueAnimator running = animator;
                animator = null;
                running.cancel();
            }
        }

        void clear() {
            cancelAnimation();
            highlights.remove(view);
            view.removeOnAttachStateChangeListener(this);
            if (setFill != null) {
                setFill.accept(originalFill);
            } else {
                view.getOverlay().remove(scrim);
            }
        }

        @Override
        public void onViewAttachedToWindow(View attached) {
        }

        @Override
        public void onViewDetachedFromWindow(View detached) {
            if (target == detached) {
                setTarget(null, true);
            } else {
                clear();
            }
        }
    }

    private static final class HoverScrim extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Outline outline = new Outline();
        private final Rect shape = new Rect();
        private final View host;

        HoverScrim(View host) {
            this.host = host;
            paint.setColor(ContextCompat.getColor(host.getContext(), R.color.home_sage));
            paint.setAlpha(0);
        }

        @Override
        public void draw(Canvas canvas) {
            outline.setEmpty();
            if (host.getOutlineProvider() != null) {
                host.getOutlineProvider().getOutline(host, outline);
            }
            float radius = outline.getRadius();
            if (!outline.getRect(shape)) {
                shape.set(getBounds());
                radius = 10 * host.getResources().getDisplayMetrics().density;
            }
            radius = Math.max(0, radius);
            canvas.drawRoundRect(shape.left, shape.top, shape.right, shape.bottom, radius, radius, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
