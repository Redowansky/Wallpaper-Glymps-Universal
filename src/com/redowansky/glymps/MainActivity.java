package com.redowansky.glymps;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

public class MainActivity extends Activity {
    public static final String PREFS = "glymps";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_WIFI_ONLY = "wifi_only";
    public static final String KEY_STATUS = "status";
    public static final String KEY_INTERVAL = "interval_ms";

    // Timer options: ∞ = every 30s always, then 1 / 5 / 30 / 60 / 120 minutes
    public static final long[] INTERVAL_VALUES = {30000, 60000, 300000, 1800000, 3600000, 7200000};
    public static final String[] INTERVAL_LABELS = {
        "\u221E  Every 30 seconds — always",
        "1 minute",
        "5 minutes",
        "30 minutes",
        "60 minutes",
        "120 minutes"
    };

    private TextView tvStatus;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        Switch swEnabled = findViewById(R.id.swEnabled);
        CheckBox cbWifiOnly = findViewById(R.id.cbWifiOnly);
        Button btnNow = findViewById(R.id.btnNow);
        tvStatus = findViewById(R.id.tvStatus);

        swEnabled.setChecked(prefs.getBoolean(KEY_ENABLED, true));
        cbWifiOnly.setChecked(prefs.getBoolean(KEY_WIFI_ONLY, true));

        Spinner spInterval = findViewById(R.id.spInterval);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, INTERVAL_LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spInterval.setAdapter(adapter);
        long savedInterval = prefs.getLong(KEY_INTERVAL, 30000);
        int sel = 0;
        for (int i = 0; i < INTERVAL_VALUES.length; i++) {
            if (INTERVAL_VALUES[i] == savedInterval) sel = i;
        }
        spInterval.setSelection(sel);
        spInterval.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                long v = INTERVAL_VALUES[pos];
                if (prefs.getLong(KEY_INTERVAL, 30000) != v) {
                    prefs.edit().putLong(KEY_INTERVAL, v).apply();
                    // Restart the service so its timer picks up the new interval
                    stopService(new Intent(MainActivity.this, GlympsService.class));
                    restartService();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        swEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.edit().putBoolean(KEY_ENABLED, checked).apply();
                restartService();
                refreshStatus();
            }
        });
        cbWifiOnly.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.edit().putBoolean(KEY_WIFI_ONLY, checked).apply();
            }
        });
        btnNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, GlympsService.class);
                i.setAction(GlympsService.ACTION_CHANGE_NOW);
                startService(i);
                tvStatus.setText("Status: changing now…");
            }
        });
        Button btnRoot = findViewById(R.id.btnRoot);
        btnRoot.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tvStatus.setText("Status: asking for root… (allow it in KernelSU if it pops up)");
                if (!RootHelper.hasSu()) {
                    tvStatus.setText("Status: no su binary found — is KernelSU root enabled for this app?");
                    return;
                }
                RootHelper.whitelist(new RootHelper.Callback() {
                    @Override public void onResult(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (ok) {
                                    tvStatus.setText("Status: root whitelist done at " + new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date()) + " — Glymps is now exempt from Doze/background kills. " + message.trim());
                                } else {
                                    tvStatus.setText("Status: root command failed — did you allow root for Glymps in KernelSU? " + message.trim());
                                }
                                restartService();
                            }
                        });
                    }
                });
            }
        });
        Button btnBattery = findViewById(R.id.btnBattery);
        btnBattery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    i.setData(android.net.Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    Intent i = new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    startActivity(i);
                }
            }
        });

        restartService();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void restartService() {
        startService(new Intent(this, GlympsService.class));
    }

    private void refreshStatus() {
        String s = prefs.getString(KEY_STATUS, "Status: not run yet");
        tvStatus.setText(s);
    }
}
