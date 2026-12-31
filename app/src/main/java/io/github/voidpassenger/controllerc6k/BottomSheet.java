package io.github.voidpassenger.controllerc6k;

import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class BottomSheet extends FrameLayout {
    final LinearLayout body;
    boolean closing;
    private final MainActivity activity;
    private final View scrim;
    private final FrameLayout handle;
    private TextView later;
    private final Runnable countdown = () -> { if (later != null) setCountdown(1); };
    private final Runnable unlock = this::releaseDismissal;
    private final FrameLayout panel;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final int touchSlop;
    private float initialY;
    private float initialX;
    private boolean draggable;
    private boolean dragging;

    BottomSheet(MainActivity activity, String title) {
        super(activity);
        this.activity = activity;
        touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        Palette palette = activity.palette();
        scrim = new View(activity);
        scrim.setBackgroundColor(0xa6000000);
        scrim.setAlpha(0);
        activity.click(scrim, activity.getString(R.string.close_panel), this::dismiss);
        addView(scrim, new LayoutParams(-1, -1));
        panel = new FrameLayout(activity);
        boolean drawer = title == null;
        android.graphics.drawable.GradientDrawable surface = activity.shape(palette.background(), 0, 0);
        float radius = activity.dp(26);
        surface.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        panel.setBackground(surface);
        panel.setClipToOutline(true);
        panel.setClickable(true);
        panel.setFocusableInTouchMode(true);
        panel.setAccessibilityPaneTitle(drawer ? activity.getString(R.string.shortcuts) : title);
        addView(panel, new LayoutParams(activity.dp(activity.maxWidth()), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        panel.addView(scroll, new LayoutParams(-1, -2));
        content = activity.column();
        content.setPadding(activity.dp(18), 0, activity.dp(18), activity.dp(15));
        scroll.addView(content);
        handle = new FrameLayout(activity);
        content.addView(handle, new LinearLayout.LayoutParams(-1, activity.dp(36)));
        View grip = new View(activity);
        grip.setBackground(activity.shape(palette.muted(), 3, 0));
        grip.setAlpha(.65f);
        handle.addView(grip, new LayoutParams(activity.dp(84), activity.dp(5), Gravity.CENTER));
        activity.click(handle, activity.getString(R.string.close_panel), this::dismiss);
        if (!drawer) {
            TextView heading = activity.label(title, 24, palette.text(), true);
            heading.setAccessibilityHeading(true);
            heading.setPadding(activity.dp(2), 0, 0, activity.dp(13));
            content.addView(heading);
        }
        body = activity.column();
        content.addView(body, new LinearLayout.LayoutParams(-1, -2));
    }

    void updateBottomInset(int inset) {
        LayoutParams params = (LayoutParams) getLayoutParams();
        if (params.bottomMargin != -inset) {
            params.bottomMargin = -inset;
            content.setPadding(content.getPaddingLeft(), 0, content.getPaddingRight(), activity.dp(14) + inset);
            requestLayout();
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int height = MeasureSpec.getSize(heightSpec);
        int width = MeasureSpec.getSize(widthSpec);
        int maxHeight = Math.max(0, height - activity.dp(height > activity.dp(420) ? 62 : 7));
        panel.measure(MeasureSpec.makeMeasureSpec(Math.min(width, activity.dp(activity.maxWidth())), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
        LayoutParams p = (LayoutParams) panel.getLayoutParams();
        p.height = panel.getMeasuredHeight();
        p.width = Math.min(width, activity.dp(activity.maxWidth()));
        super.onMeasure(widthSpec, heightSpec);
    }

    void show() {
        panel.setAlpha(0);
        panel.post(() -> {
            if (closing) return;
            panel.setTranslationY(panel.getHeight());
            panel.setAlpha(1);
            panel.animate().translationY(0).setDuration(330).setInterpolator(new DecelerateInterpolator(1.6f)).start();
            scrim.animate().alpha(1).setDuration(245).start();
        });
    }

    // Only automatic update offers use this guard. Actions like downloading stay available.
    void protectDismissal(TextView later) {
        this.later = later;
        later.setEnabled(false);
        later.setAlpha(.68f);
        handle.setEnabled(false);
        scrim.setEnabled(false);
        setCountdown(2);
        postDelayed(countdown, 1000);
        postDelayed(unlock, 2000);
    }

    private void setCountdown(int seconds) {
        later.setText(activity.getString(R.string.later) + "  ·  " + seconds + " s");
    }

    void releaseDismissal() {
        removeCallbacks(countdown);
        removeCallbacks(unlock);
        if (later == null) return;
        later.setText(R.string.later);
        later.setEnabled(true);
        later.setAlpha(1f);
        later = null;
        handle.setEnabled(true);
        scrim.setEnabled(true);
    }

    @Override protected void onDetachedFromWindow() {
        releaseDismissal();
        super.onDetachedFromWindow();
    }

    void dismiss() {
        if (closing || later != null) return;
        closing = true;
        View focus = findFocus();
        if (focus instanceof android.widget.EditText) {
            activity.getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
        panel.animate().translationY(panel.getHeight()).setDuration(210)
            .withEndAction(() -> activity.removeSheet(this)).start();
        scrim.animate().alpha(0).setDuration(210).start();
    }

    void closeImmediately() {
        closing = true;
        panel.animate().cancel();
        scrim.animate().cancel();
        activity.removeSheet(this);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (closing) return true;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                initialY = ev.getY(); initialX = ev.getX();
                dragging = false;
                draggable = later == null && initialY >= panel.getTop() && !scroll.canScrollVertically(-1)
                    && initialX >= panel.getLeft() && initialX <= panel.getRight();
            }
            case MotionEvent.ACTION_MOVE -> {
                float distance = ev.getY() - initialY;
                if (draggable && distance > touchSlop && distance > Math.abs(ev.getX() - initialX)) {
                    dragging = true; return true;
                }
            }
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (closing) return true;
        if (!dragging) return super.onTouchEvent(event);
        float distance = Math.max(0, event.getY() - initialY);
        if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            panel.setTranslationY(distance);
            scrim.setAlpha(Math.max(.15f, 1 - distance / panel.getHeight()));
        } else if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (event.getActionMasked() == MotionEvent.ACTION_UP
                    && distance > Math.min(panel.getHeight() * .27f, activity.dp(94))) dismiss();
            else {
                panel.animate().translationY(0).setDuration(200).start();
                scrim.animate().alpha(1).setDuration(200).start();
            }
        }
        return true;
    }
}
