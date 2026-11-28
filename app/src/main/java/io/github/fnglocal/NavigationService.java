package io.github.fnglocal;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public final class NavigationService extends AccessibilityService {
    static final String PREFERENCES = "navigation";
    static final String PAUSED = "paused";
    static final String SHOW_ZONES = "show_zones";

    private static final String TAG = "EdgeNavigation";
    private static final int INSET_RETRY_MILLIS = 500;
    private static final int MAX_INSET_RETRIES = 20;

    private final List<SwipeZoneView> zones = new ArrayList<>(3);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable retryInsets = this::refreshZones;
    private final Runnable applyZoneSettings = () -> {
        removeZones();
        refreshZones();
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener =
            (preferences, key) -> {
                if (SHOW_ZONES.equals(key)) {
                    for (var zone : zones) {
                        zone.setZoneVisible(preferences.getBoolean(SHOW_ZONES, false));
                    }
                } else if (PAUSED.equals(key)) {
                    refreshZones();
                } else if (GestureZone.ownsPreference(key)) {
                    // Group the changes generated as a slider moves.
                    handler.removeCallbacks(applyZoneSettings);
                    handler.postDelayed(applyZoneSettings, 80);
                }
            };
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                removeZones();
            } else {
                refreshZones();
            }
        }
    };

    private SharedPreferences preferences;
    private WindowManager windows;
    private KeyguardManager keyguard;
    private PowerManager power;
    private int insetRetries;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        if (preferences == null) {
            windows = getSystemService(WindowManager.class);
            keyguard = getSystemService(KeyguardManager.class);
            power = getSystemService(PowerManager.class);
            preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
            preferences.registerOnSharedPreferenceChangeListener(preferenceListener);
            var screenEvents = new IntentFilter(Intent.ACTION_SCREEN_ON);
            screenEvents.addAction(Intent.ACTION_SCREEN_OFF);
            screenEvents.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(screenReceiver, screenEvents, Context.RECEIVER_NOT_EXPORTED);
        }
        refreshZones();
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        removeZones();
        refreshZones();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        disconnect();
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Gesture recognition only uses touches that start in an overlay.
    }

    @Override
    public void onInterrupt() {
        for (var zone : zones) {
            zone.cancelSwipe();
        }
    }

    private void disconnect() {
        removeZones();
        if (preferences != null) {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
            unregisterReceiver(screenReceiver);
            preferences = null;
        }
    }

    // Swipe directions are tied to the physical edges, including in RTL locales.
    @SuppressLint("RtlHardcoded")
    private void refreshZones() {
        handler.removeCallbacks(retryInsets);
        if (preferences == null || preferences.getBoolean(PAUSED, false)
                || !power.isInteractive() || keyguard.isKeyguardLocked()) {
            removeZones();
            return;
        }
        if (!zones.isEmpty()) {
            return;
        }

        boolean useLeft = GestureZone.LEFT.isEnabled(preferences);
        boolean useRight = GestureZone.RIGHT.isEnabled(preferences);
        boolean useBottom = GestureZone.BOTTOM.isEnabled(preferences);
        if (!useLeft && !useRight && !useBottom) {
            return;
        }

        WindowMetrics metrics = windows.getCurrentWindowMetrics();
        WindowInsets insets = metrics.getWindowInsets();
        boolean hasNavigationBar = !Insets.NONE.equals(
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()));
        // System UI can publish the button bar after the service starts at boot.
        if (!hasNavigationBar && insetRetries < MAX_INSET_RETRIES) {
            insetRetries++;
            handler.postDelayed(retryInsets, INSET_RETRY_MILLIS);
            return;
        }
        Insets safe = insets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        Rect bounds = metrics.getBounds();
        int safeWidth = bounds.width() - safe.left - safe.right;
        int safeHeight = bounds.height() - safe.top - safe.bottom;
        int leftWidth = useLeft ? Math.min(dp(GestureZone.LEFT.widthDp(preferences)), safeWidth / 3) : 0;
        int rightWidth = useRight ? Math.min(dp(GestureZone.RIGHT.widthDp(preferences)), safeWidth / 3) : 0;
        // Reserve side space so the centered bottom zone cannot overlap either side.
        int bottomWidth = safeWidth - 2 * Math.max(leftWidth, rightWidth);
        Configuration config = getResources().getConfiguration();
        try {
            int verticalCenter = (safe.top - safe.bottom) / 2;
            if (useLeft) {
                addZone(GestureZone.LEFT, Gravity.LEFT | Gravity.CENTER_VERTICAL, leftWidth,
                        Math.min(dp(GestureZone.LEFT.heightDp(preferences, config)), safeHeight),
                        safe.left, verticalCenter);
            }
            if (useRight) {
                addZone(GestureZone.RIGHT, Gravity.RIGHT | Gravity.CENTER_VERTICAL, rightWidth,
                        Math.min(dp(GestureZone.RIGHT.heightDp(preferences, config)), safeHeight),
                        safe.right, verticalCenter);
            }
            if (useBottom && hasNavigationBar) {
                addZone(GestureZone.BOTTOM, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL,
                        Math.min(dp(GestureZone.BOTTOM.widthDp(preferences)), bottomWidth),
                        Math.min(dp(GestureZone.BOTTOM.heightDp(preferences, config)), safeHeight),
                        (safe.left - safe.right) / 2, safe.bottom);
            } else if (useBottom) {
                Log.w(TAG, "Navigation bar insets are unavailable. Only side swipes are enabled.");
            }
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException failure) {
            removeZones();
            Log.w(TAG, "Could not attach gesture overlays", failure);
        }
    }

    private void addZone(GestureZone edge, int gravity, int width, int height, int x, int y) {
        if (width <= 0 || height <= 0) {
            return;
        }
        var zone = new SwipeZoneView(this, edge, this::navigate);
        zone.setZoneVisible(preferences.getBoolean(SHOW_ZONES, false));
        var params = new WindowManager.LayoutParams(
                width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
                PixelFormat.TRANSLUCENT);
        params.gravity = gravity;
        params.x = x;
        params.y = y;
        params.setTitle("Edge Navigation " + edge.name());
        // Bar offsets come from display metrics. Fit the keyboard separately as it opens.
        params.setFitInsetsTypes(WindowInsets.Type.ime());
        windows.addView(zone, params);
        zones.add(zone);
    }

    private void removeZones() {
        handler.removeCallbacks(applyZoneSettings);
        handler.removeCallbacks(retryInsets);
        insetRetries = 0;
        for (var zone : zones) {
            zone.cancelSwipe();
            windows.removeViewImmediate(zone);
        }
        zones.clear();
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private void navigate(int action) {
        if (!power.isInteractive() || keyguard.isKeyguardLocked()) {
            return;
        }
        if (!performGlobalAction(action)) {
            int label = switch (action) {
                case GLOBAL_ACTION_BACK -> R.string.back;
                case GLOBAL_ACTION_HOME -> R.string.home;
                default -> R.string.recents;
            };
            Toast.makeText(this, getString(R.string.action_unavailable, getString(label)),
                    Toast.LENGTH_SHORT).show();
        }
    }
}
