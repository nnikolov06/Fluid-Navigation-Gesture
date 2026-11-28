package io.github.fnglocal;

import static android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK;
import static android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME;
import static android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

// Zones are created programmatically with a physical edge and an action callback.
@SuppressLint("ViewConstructor")
final class SwipeZoneView extends View {

    private static final int HOLD_MILLIS = 300;

    private final GestureZone edge;
    private final float swipeDistance;
    private final IntConsumer navigate;
    private final Runnable recents = this::openRecents;

    private float startX;
    private float startY;
    private boolean tracking;
    private boolean holdPending;

    SwipeZoneView(Context context, GestureZone edge, IntConsumer navigate) {
        super(context);
        this.edge = edge;
        this.navigate = navigate;
        swipeDistance = 36 * getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setZoneVisible(boolean visible) {
        setBackgroundColor(visible ? 0x994BAE97 : Color.TRANSPARENT);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                cancelSwipe();
                startX = event.getRawX();
                startY = event.getRawY();
                tracking = true;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (tracking && edge == GestureZone.BOTTOM) {
                    boolean qualifies = qualifies(event);
                    if (qualifies && !holdPending) {
                        holdPending = postDelayed(recents, HOLD_MILLIS);
                    } else if (!qualifies && holdPending) {
                        cancelHold();
                    }
                }
            }
            case MotionEvent.ACTION_UP -> {
                boolean completed = tracking && qualifies(event);
                cancelSwipe();
                if (completed) {
                    performClick();
                }
            }
            case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancelSwipe();
            default -> { }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        navigate.accept(edge == GestureZone.BOTTOM ? GLOBAL_ACTION_HOME : GLOBAL_ACTION_BACK);
        return true;
    }

    void cancelSwipe() {
        tracking = false;
        cancelHold();
    }

    private void cancelHold() {
        removeCallbacks(recents);
        holdPending = false;
    }

    private void openRecents() {
        cancelSwipe();
        navigate.accept(GLOBAL_ACTION_RECENTS);
    }

    private boolean qualifies(MotionEvent event) {
        float dx = event.getRawX() - startX;
        float dy = event.getRawY() - startY;
        float inward = switch (edge) {
            case LEFT -> dx;
            case RIGHT -> -dx;
            case BOTTOM -> -dy;
        };
        float sideways = Math.abs(edge == GestureZone.BOTTOM ? dx : dy);
        return inward >= swipeDistance && inward >= 1.25f * sideways;
    }
}
