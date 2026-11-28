package io.github.fnglocal;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.IntConsumer;

public final class SettingsActivity extends Activity {
    private final AccessibilityManager.AccessibilityServicesStateChangeListener serviceStatusListener =
            this::updateServiceStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        TextView version = findViewById(R.id.app_version);
        version.setText(getString(R.string.app_version, BuildConfig.VERSION_NAME));
        getWindow().getInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        findViewById(R.id.settings_scroll).setOnApplyWindowInsetsListener((view, insets) -> {
            var safe = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        findViewById(R.id.open_accessibility).setOnClickListener(
                view -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        SharedPreferences preferences = getSharedPreferences(
                NavigationService.PREFERENCES, MODE_PRIVATE);
        bindSwitch(R.id.pause_gestures, preferences, NavigationService.PAUSED);
        bindSwitch(R.id.show_zones, preferences, NavigationService.SHOW_ZONES);
        ViewGroup zoneSettings = findViewById(R.id.zone_settings);
        for (GestureZone zone : GestureZone.values()) {
            addZoneSettings(zoneSettings, zone, preferences);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        var manager = getSystemService(AccessibilityManager.class);
        manager.addAccessibilityServicesStateChangeListener(getMainExecutor(), serviceStatusListener);
        updateServiceStatus(manager);
    }

    @Override
    protected void onStop() {
        getSystemService(AccessibilityManager.class)
                .removeAccessibilityServicesStateChangeListener(serviceStatusListener);
        super.onStop();
    }

    private void updateServiceStatus(AccessibilityManager manager) {
        boolean enabled = manager.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK).stream().anyMatch(info -> {
            var service = info.getResolveInfo().serviceInfo;
            return getPackageName().equals(service.packageName)
                    && NavigationService.class.getName().equals(service.name);
        });
        TextView status = findViewById(R.id.service_status);
        status.setText(enabled ? R.string.accessibility_on : R.string.accessibility_off);
    }

    private void bindSwitch(int id, SharedPreferences preferences, String key) {
        Switch toggle = findViewById(id);
        toggle.setChecked(preferences.getBoolean(key, false));
        toggle.setOnCheckedChangeListener((view, checked) ->
                preferences.edit().putBoolean(key, checked).apply());
    }

    private void addZoneSettings(ViewGroup parent, GestureZone zone, SharedPreferences preferences) {
        View controls = getLayoutInflater().inflate(R.layout.zone_settings, parent, false);
        // Every row uses the same resource IDs. Preferences restore each row's values.
        controls.setSaveFromParentEnabled(false);
        parent.addView(controls);

        Switch enabled = controls.findViewById(R.id.zone_enabled);
        enabled.setText(zone.label);
        enabled.setChecked(zone.isEnabled(preferences));
        enabled.setOnCheckedChangeListener((view, checked) -> zone.setEnabled(preferences, checked));

        View dimensions = controls.findViewById(R.id.zone_dimensions);
        Button size = controls.findViewById(R.id.zone_size);
        size.setContentDescription(getString(R.string.zone_size_show, getString(zone.label)));
        size.setOnClickListener(view -> {
            boolean show = dimensions.getVisibility() == View.GONE;
            dimensions.setVisibility(show ? View.VISIBLE : View.GONE);
            size.setText(show ? R.string.zone_size_done : R.string.zone_size);
            size.setContentDescription(getString(show ? R.string.zone_size_hide
                    : R.string.zone_size_show, getString(zone.label)));
        });

        bindSize(controls.findViewById(R.id.zone_width), controls.findViewById(R.id.zone_width_value),
                R.string.zone_width_value, zone.width, zone.widthDp(preferences),
                dp -> zone.setWidthDp(preferences, dp));
        bindSize(controls.findViewById(R.id.zone_height), controls.findViewById(R.id.zone_height_value),
                R.string.zone_height_value, zone.height,
                zone.heightDp(preferences, getResources().getConfiguration()),
                dp -> zone.setHeightDp(preferences, dp));
    }

    private void bindSize(SeekBar slider, TextView value, int format, GestureZone.Size size,
                          int initialDp, IntConsumer save) {
        slider.setId(View.generateViewId());
        value.setLabelFor(slider.getId());
        slider.setMax(size.maxDp());
        slider.setMin(size.minDp());
        slider.setProgress(initialDp);
        value.setText(getString(format, initialDp));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int dp, boolean fromUser) {
                value.setText(getString(format, dp));
                if (fromUser) {
                    save.accept(dp);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }
}
